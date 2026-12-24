-- =============================================================================
-- CineRent – 03_packages/pkg_maintenance.sql
-- Check of the controlled denormalisation (ZBD 12.5): the totals kept in CUSTOMER
-- by the compensating triggers are compared with the values computed from
-- RENTAL_ITEM and PAYMENT. Run every night by CINERENT_RECONCILE_TOTALS.
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_maintenance AS
  -- Number of customers whose totals differ; p_fix = 'Y' also corrects them.
  -- The differences are written with DBMS_OUTPUT, which the scheduler keeps in
  -- USER_SCHEDULER_JOB_RUN_DETAILS.OUTPUT.
  FUNCTION reconcile_customer_totals (p_fix IN VARCHAR2 DEFAULT 'N') RETURN NUMBER;
END pkg_maintenance;
/

CREATE OR REPLACE PACKAGE BODY pkg_maintenance AS

  FUNCTION reconcile_customer_totals (p_fix IN VARCHAR2 DEFAULT 'N') RETURN NUMBER IS
    v_count PLS_INTEGER := 0;
  BEGIN
    FOR r IN (
      SELECT c.customer_id,
             c.unpaid_late_fees    AS kept_unpaid,
             c.outstanding_balance AS kept_balance,
             c.open_items          AS kept_open,
             NVL(i.late_fees, 0) - NVL(p.paid_late_fees, 0)     AS unpaid,
             NVL(i.fees, 0) + NVL(i.late_fees, 0) - NVL(p.paid, 0) AS balance,
             NVL(i.open_items, 0)                              AS open_items
        FROM customer c
        LEFT JOIN (SELECT r.customer_id,
                          SUM(ri.fee)      AS fees,
                          SUM(ri.late_fee) AS late_fees,
                          COUNT(CASE WHEN ri.returned_at IS NULL THEN 1 END) AS open_items
                     FROM rental r
                     JOIN rental_item ri ON ri.rental_id = r.rental_id
                    GROUP BY r.customer_id) i ON i.customer_id = c.customer_id
        LEFT JOIN (SELECT r.customer_id,
                          SUM(p.amount) AS paid,
                          SUM(CASE WHEN p.payment_type = 'LATE_FEE' THEN p.amount END) AS paid_late_fees
                     FROM payment p
                     JOIN rental r ON r.rental_id = p.rental_id
                    GROUP BY r.customer_id) p ON p.customer_id = c.customer_id)
    LOOP
      IF r.kept_unpaid <> r.unpaid OR r.kept_balance <> r.balance OR r.kept_open <> r.open_items THEN
        v_count := v_count + 1;
        DBMS_OUTPUT.PUT_LINE('customer ' || r.customer_id
          || ': unpaid ' || r.kept_unpaid || ' -> ' || r.unpaid
          || ', balance ' || r.kept_balance || ' -> ' || r.balance
          || ', open items ' || r.kept_open || ' -> ' || r.open_items);
        IF p_fix = 'Y' THEN
          UPDATE customer
             SET unpaid_late_fees    = r.unpaid,
                 outstanding_balance = r.balance,
                 open_items          = r.open_items
           WHERE customer_id = r.customer_id;
        END IF;
      END IF;
    END LOOP;
    RETURN v_count;
  END reconcile_customer_totals;

END pkg_maintenance;
/
