-- =============================================================================
-- CineRent – 03_packages/pkg_rental.pkb
-- =============================================================================
CREATE OR REPLACE PACKAGE BODY pkg_rental AS

  e_resource_busy EXCEPTION;
  PRAGMA EXCEPTION_INIT(e_resource_busy, -54);

  -- RB-08: late fees not covered by LATE_FEE payments
  FUNCTION unpaid_late_fees (p_customer_id IN NUMBER) RETURN NUMBER IS
    v_fees NUMBER;
    v_paid NUMBER;
  BEGIN
    SELECT NVL(SUM(ri.late_fee), 0)
      INTO v_fees
      FROM rental_item ri
      JOIN rental r ON r.rental_id = ri.rental_id
     WHERE r.customer_id = p_customer_id;

    SELECT NVL(SUM(p.amount), 0)
      INTO v_paid
      FROM payment p
      JOIN rental r ON r.rental_id = p.rental_id
     WHERE r.customer_id = p_customer_id
       AND p.payment_type = 'LATE_FEE';

    RETURN GREATEST(v_fees - v_paid, 0);
  END unpaid_late_fees;

  FUNCTION check_out (p_customer_id IN NUMBER,
                      p_employee_id IN NUMBER,
                      p_store_id    IN NUMBER,
                      p_barcodes    IN t_barcodes) RETURN NUMBER IS
    v_limit        company.rental_limit%TYPE;
    v_open_items   PLS_INTEGER;
    v_company_id   customer.company_id%TYPE;
    v_blocked      customer.is_blocked%TYPE;
    v_unpaid       NUMBER;
    v_rental_id    rental.rental_id%TYPE;
    v_copy         media_copy%ROWTYPE;
    v_new_release  movie.is_new_release%TYPE;
    v_price        price_list%ROWTYPE;
    v_reservation  reservation.reservation_id%TYPE;
  BEGIN
    IF p_barcodes IS NULL OR p_barcodes.COUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_not_found, 'No copies scanned');
    END IF;

    BEGIN
      -- locking the customer row serialises concurrent check-outs
      SELECT c.rental_limit
        INTO v_limit
        FROM customer cu
        JOIN company c ON c.company_id = cu.company_id
       WHERE cu.customer_id = p_customer_id
         FOR UPDATE OF cu.is_blocked WAIT 5;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_found, 'Customer not found: ' || p_customer_id);
    END;

    SELECT company_id, is_blocked
      INTO v_company_id, v_blocked
      FROM customer
     WHERE customer_id = p_customer_id;

    IF v_blocked = 'Y' THEN
      RAISE_APPLICATION_ERROR(e_blocked, 'Customer is blocked');
    END IF;

    v_unpaid := unpaid_late_fees(p_customer_id);
    IF v_unpaid > 0 THEN
      RAISE_APPLICATION_ERROR(e_unpaid_balance,
        'Unpaid late fees: ' || TO_CHAR(v_unpaid, 'FM999990.00'));
    END IF;

    -- limit checked before inserting items, not in a row-level trigger
    SELECT COUNT(*)
      INTO v_open_items
      FROM rental_item ri
      JOIN rental r ON r.rental_id = ri.rental_id
     WHERE r.customer_id = p_customer_id
       AND ri.returned_at IS NULL;

    IF v_open_items + p_barcodes.COUNT > v_limit THEN
      RAISE_APPLICATION_ERROR(e_limit_exceeded,
        'Rental limit exceeded (' || v_limit || ')');
    END IF;

    INSERT INTO rental (company_id, customer_id, employee_id, store_id)
    VALUES (v_company_id, p_customer_id, p_employee_id, p_store_id)
    RETURNING rental_id INTO v_rental_id;

    FOR i IN 1 .. p_barcodes.COUNT LOOP
      BEGIN
        SELECT *
          INTO v_copy
          FROM media_copy
         WHERE barcode = p_barcodes(i)
           FOR UPDATE NOWAIT;
      EXCEPTION
        WHEN NO_DATA_FOUND THEN
          RAISE_APPLICATION_ERROR(e_not_found, 'Copy not found: ' || p_barcodes(i));
        WHEN e_resource_busy THEN
          RAISE_APPLICATION_ERROR(e_not_available,
            'Copy is being processed at another counter: ' || p_barcodes(i));
      END;

      v_reservation := NULL;
      IF v_copy.status = 'RESERVED' THEN
        BEGIN
          SELECT reservation_id
            INTO v_reservation
            FROM reservation
           WHERE copy_id = v_copy.copy_id
             AND status = 'READY'
             AND customer_id = p_customer_id;
        EXCEPTION
          WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(e_reserved,
              'Copy is reserved for another customer: ' || p_barcodes(i));
        END;
      ELSIF v_copy.status <> 'AVAILABLE' THEN
        RAISE_APPLICATION_ERROR(e_not_available,
          'Copy is not available (' || v_copy.status || '): ' || p_barcodes(i));
      END IF;

      SELECT is_new_release
        INTO v_new_release
        FROM movie
       WHERE movie_id = v_copy.movie_id;

      BEGIN
        SELECT *
          INTO v_price
          FROM (SELECT *
                  FROM price_list
                 WHERE company_id = v_company_id
                   AND format_code = v_copy.format_code
                   AND is_new_release = v_new_release
                   AND valid_from <= TRUNC(SYSDATE)
                 ORDER BY valid_from DESC)
         WHERE ROWNUM = 1;
      EXCEPTION
        WHEN NO_DATA_FOUND THEN
          RAISE_APPLICATION_ERROR(e_no_price,
            'No price list for format ' || v_copy.format_code);
      END;

      -- RB-09 (age rating) is checked by trigger rental_item_age_trg
      INSERT INTO rental_item (rental_id, copy_id, company_id, price_list_id,
                               due_date, fee, late_fee_rate)
      VALUES (v_rental_id, v_copy.copy_id, v_company_id, v_price.price_list_id,
              fn_due_date(SYSDATE, v_price.rental_days),
              fn_rental_fee(v_price.price_list_id),
              v_price.daily_late_fee);

      UPDATE media_copy
         SET status = 'RENTED'
       WHERE copy_id = v_copy.copy_id;

      IF v_reservation IS NOT NULL THEN
        UPDATE reservation
           SET status = 'FULFILLED'
         WHERE reservation_id = v_reservation;
      END IF;
    END LOOP;

    RETURN v_rental_id;
  EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
      -- rental_item_open_uix: the copy already has an open rental item
      RAISE_APPLICATION_ERROR(e_not_available, 'Copy is already rented');
  END check_out;

  FUNCTION check_in (p_barcode  IN VARCHAR2,
                     p_store_id IN NUMBER,
                     p_damaged  IN BOOLEAN DEFAULT FALSE) RETURN NUMBER IS
    v_copy      media_copy%ROWTYPE;
    v_rental_id rental_item.rental_id%TYPE;
    v_days      rental_item.days_late%TYPE;
    v_rate      rental_item.late_fee_rate%TYPE;
    v_late_fee  rental_item.late_fee%TYPE;
    v_assigned  BOOLEAN := FALSE;
  BEGIN
    BEGIN
      SELECT *
        INTO v_copy
        FROM media_copy
       WHERE barcode = p_barcode
         FOR UPDATE WAIT 5;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        -- also a copy of another company: VPD hides it (UC-03, 1a)
        RAISE_APPLICATION_ERROR(e_not_found, 'Copy not found: ' || p_barcode);
    END;

    UPDATE rental_item
       SET returned_at = SYSTIMESTAMP
     WHERE copy_id = v_copy.copy_id
       AND returned_at IS NULL
    RETURNING rental_id, late_fee_rate
         INTO v_rental_id, v_rate;

    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_not_rented, 'Copy is not rented: ' || p_barcode);
    END IF;

    -- days late come from the virtual column (one definition, fixed in BUG-04)
    SELECT days_late
      INTO v_days
      FROM rental_item
     WHERE rental_id = v_rental_id
       AND copy_id = v_copy.copy_id;

    -- RB-05: late fee for every started day after the due date
    v_late_fee := NVL(v_days, 0) * v_rate;
    UPDATE rental_item
       SET late_fee = v_late_fee
     WHERE rental_id = v_rental_id
       AND copy_id = v_copy.copy_id;

    IF p_damaged THEN
      UPDATE media_copy
         SET status = 'DAMAGED',
             condition = 'DAMAGED',
             store_id = p_store_id
       WHERE copy_id = v_copy.copy_id;
    ELSE
      -- the first reservation waiting in this store gets the copy (FR-18)
      v_assigned := pkg_reservation.assign_copy(v_copy.copy_id, v_copy.movie_id,
                                                p_store_id, v_copy.format_code);
      UPDATE media_copy
         SET status = CASE WHEN v_assigned THEN 'RESERVED' ELSE 'AVAILABLE' END,
             store_id = p_store_id
       WHERE copy_id = v_copy.copy_id;
    END IF;

    RETURN v_late_fee;
  END check_in;

  PROCEDURE extend (p_rental_id IN NUMBER, p_copy_id IN NUMBER) IS
    v_due_date  rental_item.due_date%TYPE;
    v_price_id  rental_item.price_list_id%TYPE;
    v_movie_id  media_copy.movie_id%TYPE;
    v_days      price_list.rental_days%TYPE;
    v_waiting   PLS_INTEGER;
  BEGIN
    BEGIN
      SELECT due_date, price_list_id
        INTO v_due_date, v_price_id
        FROM rental_item
       WHERE rental_id = p_rental_id
         AND copy_id = p_copy_id
         AND returned_at IS NULL
         FOR UPDATE;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_rented, 'No open rental item for the copy');
    END;

    IF v_due_date < TRUNC(SYSDATE) THEN
      RAISE_APPLICATION_ERROR(e_cannot_extend, 'Overdue items cannot be extended');
    END IF;

    SELECT movie_id INTO v_movie_id FROM media_copy WHERE copy_id = p_copy_id;
    SELECT COUNT(*)
      INTO v_waiting
      FROM reservation
     WHERE movie_id = v_movie_id
       AND status = 'PENDING';
    IF v_waiting > 0 THEN
      RAISE_APPLICATION_ERROR(e_cannot_extend, 'A reservation is waiting for this movie');
    END IF;

    SELECT rental_days INTO v_days FROM price_list WHERE price_list_id = v_price_id;

    UPDATE rental_item
       SET due_date = due_date + v_days,
           fee = fee + fn_rental_fee(v_price_id)
     WHERE rental_id = p_rental_id
       AND copy_id = p_copy_id;
  END extend;

END pkg_rental;
/
