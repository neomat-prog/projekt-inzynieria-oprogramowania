-- =============================================================================
-- CineRent – 04_triggers.sql
-- Triggers built on the event – condition – action model (ZBD section 12):
--   RB-02  history of copy statuses and locations (6NF tables)
--   RB-09  age rating on check-out
--   RB-12  consent history is never changed
--   RB-13  no cycles in the genre hierarchy
--   RB-14  the manager works in the same company
--   semantic: a copy is returned after it was rented
-- The rental limit (RB-06) is NOT checked here – see BUG-05 in the IP report:
-- a row trigger on RENTAL_ITEM would raise ORA-04091 and miss concurrent sessions.
-- Run as the schema owner CINERENT.
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

-- RB-02: every status change starts a new period in MEDIA_COPY_STATUS_HIST
CREATE OR REPLACE TRIGGER media_copy_status_hist_trg
  AFTER INSERT OR UPDATE OF status ON media_copy
  FOR EACH ROW
  WHEN (OLD.status IS NULL OR NEW.status <> OLD.status)
BEGIN
  INSERT INTO media_copy_status_hist (copy_id, company_id, status)
  VALUES (:NEW.copy_id, :NEW.company_id, :NEW.status);
END;
/

-- every move or return in another store starts a new period in MEDIA_COPY_STORE_HIST
CREATE OR REPLACE TRIGGER media_copy_store_hist_trg
  AFTER INSERT OR UPDATE OF store_id ON media_copy
  FOR EACH ROW
  WHEN (OLD.store_id IS NULL OR NEW.store_id <> OLD.store_id)
BEGIN
  INSERT INTO media_copy_store_hist (copy_id, company_id, store_id)
  VALUES (:NEW.copy_id, :NEW.company_id, :NEW.store_id);
END;
/

-- RB-09: a movie rated 18 (or 16, 12, 7) is not given to a younger customer
CREATE OR REPLACE TRIGGER rental_item_age_trg
  BEFORE INSERT ON rental_item
  FOR EACH ROW
DECLARE
  v_rating  movie.age_rating%TYPE;
  v_title   movie.title%TYPE;
  v_age     NUMBER;
BEGIN
  SELECT m.age_rating, m.title,
         TRUNC(MONTHS_BETWEEN(TRUNC(SYSDATE), cu.birth_date) / 12)
    INTO v_rating, v_title, v_age
    FROM media_copy mc
    JOIN movie m     ON m.movie_id = mc.movie_id
    JOIN rental r    ON r.rental_id = :NEW.rental_id
    JOIN customer cu ON cu.customer_id = r.customer_id
   WHERE mc.copy_id = :NEW.copy_id;

  IF v_age < TO_NUMBER(v_rating) THEN
    RAISE_APPLICATION_ERROR(-20013,
      'Age rating ' || v_rating || '+ for "' || v_title || '", customer is ' || v_age);
  END IF;
END;
/

-- semantic constraint: returned_at is not earlier than the rental
CREATE OR REPLACE TRIGGER rental_item_return_trg
  BEFORE UPDATE OF returned_at ON rental_item
  FOR EACH ROW
  WHEN (NEW.returned_at IS NOT NULL)
DECLARE
  v_rented_at rental.rented_at%TYPE;
BEGIN
  SELECT rented_at INTO v_rented_at FROM rental WHERE rental_id = :NEW.rental_id;
  IF :NEW.returned_at < v_rented_at THEN
    RAISE_APPLICATION_ERROR(-20023, 'Return time is earlier than the rental time');
  END IF;
END;
/

-- RB-12: the consent history is evidence for GDPR and cannot be changed
CREATE OR REPLACE TRIGGER customer_consent_immutable_trg
  BEFORE UPDATE OR DELETE ON customer_consent
BEGIN
  RAISE_APPLICATION_ERROR(-20024, 'Consent history cannot be changed; add a new decision');
END;
/

-- RB-13: a genre cannot be (indirectly) its own parent.
-- Compound trigger: the hierarchy is read after the statement, so there is no ORA-04091.
CREATE OR REPLACE TRIGGER genre_cycle_trg
  FOR INSERT OR UPDATE OF parent_genre_id ON genre
  COMPOUND TRIGGER

  TYPE t_ids IS TABLE OF genre.genre_id%TYPE;
  g_ids t_ids := t_ids();

  AFTER EACH ROW IS
  BEGIN
    IF :NEW.parent_genre_id IS NOT NULL THEN
      g_ids.EXTEND;
      g_ids(g_ids.LAST) := :NEW.genre_id;
    END IF;
  END AFTER EACH ROW;

  AFTER STATEMENT IS
    v_current genre.genre_id%TYPE;
    v_steps   PLS_INTEGER;
  BEGIN
    FOR i IN 1 .. g_ids.COUNT LOOP
      SELECT parent_genre_id INTO v_current FROM genre WHERE genre_id = g_ids(i);
      v_steps := 0;
      WHILE v_current IS NOT NULL LOOP
        IF v_current = g_ids(i) THEN
          RAISE_APPLICATION_ERROR(-20025, 'Cycle in the genre hierarchy at genre ' || g_ids(i));
        END IF;
        v_steps := v_steps + 1;
        EXIT WHEN v_steps > 100;
        SELECT parent_genre_id INTO v_current FROM genre WHERE genre_id = v_current;
      END LOOP;
    END LOOP;
  END AFTER STATEMENT;
END genre_cycle_trg;
/

-- RB-14: the manager belongs to the same company as the employee
CREATE OR REPLACE TRIGGER employee_manager_trg
  FOR INSERT OR UPDATE OF manager_id, company_id ON employee
  COMPOUND TRIGGER

  TYPE t_ids IS TABLE OF employee.employee_id%TYPE;
  g_ids t_ids := t_ids();

  AFTER EACH ROW IS
  BEGIN
    IF :NEW.manager_id IS NOT NULL THEN
      g_ids.EXTEND;
      g_ids(g_ids.LAST) := :NEW.employee_id;
    END IF;
  END AFTER EACH ROW;

  AFTER STATEMENT IS
    v_bad PLS_INTEGER;
  BEGIN
    FOR i IN 1 .. g_ids.COUNT LOOP
      -- under VPD a manager of another company is invisible, hence the outer join
      SELECT COUNT(*)
        INTO v_bad
        FROM employee e
        LEFT JOIN employee m ON m.employee_id = e.manager_id
       WHERE e.employee_id = g_ids(i)
         AND (m.employee_id IS NULL OR m.company_id <> e.company_id);
      IF v_bad > 0 THEN
        RAISE_APPLICATION_ERROR(-20026,
          'The manager of employee ' || g_ids(i) || ' works in another company');
      END IF;
    END LOOP;
  END AFTER STATEMENT;
END employee_manager_trg;
/

-- -----------------------------------------------------------------------------
-- Controlled denormalisation (ZBD 12.5): CUSTOMER keeps the totals that the counter
-- reads on every scan of a card. These two compensating triggers change them in the
-- same transaction as the row they come from, so a rollback undoes both.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE TRIGGER rental_item_balance_trg
  AFTER INSERT OR DELETE OR UPDATE OF fee, late_fee, returned_at ON rental_item
  FOR EACH ROW
DECLARE
  v_open_delta PLS_INTEGER := 0;

  PROCEDURE add_to_customer (p_rental_id IN NUMBER, p_amounts IN NUMBER, p_late_fees IN NUMBER,
                             p_open IN PLS_INTEGER) IS
  BEGIN
    UPDATE customer
       SET outstanding_balance = outstanding_balance + p_amounts,
           unpaid_late_fees    = unpaid_late_fees + p_late_fees,
           open_items          = open_items + p_open
     WHERE customer_id = (SELECT customer_id FROM rental WHERE rental_id = p_rental_id);
  END add_to_customer;
BEGIN
  IF :NEW.rental_id IS NOT NULL AND :NEW.returned_at IS NULL THEN
    v_open_delta := v_open_delta + 1;
  END IF;
  IF :OLD.rental_id IS NOT NULL AND :OLD.returned_at IS NULL THEN
    v_open_delta := v_open_delta - 1;
  END IF;

  IF :OLD.rental_id IS NOT NULL AND :NEW.rental_id IS NOT NULL AND :OLD.rental_id = :NEW.rental_id THEN
    add_to_customer(:NEW.rental_id,
                    :NEW.fee + :NEW.late_fee - :OLD.fee - :OLD.late_fee,
                    :NEW.late_fee - :OLD.late_fee,
                    v_open_delta);
  ELSE
    IF :OLD.rental_id IS NOT NULL THEN
      add_to_customer(:OLD.rental_id, -(:OLD.fee + :OLD.late_fee), -:OLD.late_fee,
                      CASE WHEN :OLD.returned_at IS NULL THEN -1 ELSE 0 END);
    END IF;
    IF :NEW.rental_id IS NOT NULL THEN
      add_to_customer(:NEW.rental_id, :NEW.fee + :NEW.late_fee, :NEW.late_fee,
                      CASE WHEN :NEW.returned_at IS NULL THEN 1 ELSE 0 END);
    END IF;
  END IF;
END rental_item_balance_trg;
/

CREATE OR REPLACE TRIGGER payment_balance_trg
  AFTER INSERT OR DELETE OR UPDATE OF amount, payment_type, rental_id ON payment
  FOR EACH ROW
DECLARE
  PROCEDURE add_payment (p_rental_id IN NUMBER, p_amount IN NUMBER, p_type IN VARCHAR2) IS
  BEGIN
    UPDATE customer
       SET outstanding_balance = outstanding_balance - p_amount,
           unpaid_late_fees    = unpaid_late_fees
                                 - CASE WHEN p_type = 'LATE_FEE' THEN p_amount ELSE 0 END
     WHERE customer_id = (SELECT customer_id FROM rental WHERE rental_id = p_rental_id);
  END add_payment;
BEGIN
  IF :OLD.rental_id IS NOT NULL THEN
    add_payment(:OLD.rental_id, -:OLD.amount, :OLD.payment_type);
  END IF;
  IF :NEW.rental_id IS NOT NULL THEN
    add_payment(:NEW.rental_id, :NEW.amount, :NEW.payment_type);
  END IF;
END payment_balance_trg;
/

BEGIN
  DBMS_OUTPUT.PUT_LINE('04_triggers: OK');
END;
/
