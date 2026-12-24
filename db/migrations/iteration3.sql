-- =============================================================================
-- CineRent – migrations/iteration3.sql
-- Upgrade of a database installed before iteration 3 (an existing Docker volume).
-- A new installation gets the same objects from scripts 01-06 and does not need it.
-- Run as CINERENT from the db/ directory, e.g. through db/upgrade.sh.
--   * CUSTOMER: denormalised totals with compensating triggers (ZBD 12.5)
--   * NOTIFICATION_QUEUE: e-mail with the account activation link (FR-10)
--   * PKG_MAINTENANCE and the nightly job that checks the totals
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

ALTER TABLE customer ADD (
  unpaid_late_fees     NUMBER(10,2) DEFAULT 0 NOT NULL,
  outstanding_balance  NUMBER(10,2) DEFAULT 0 NOT NULL,
  open_items           NUMBER(3)    DEFAULT 0 NOT NULL,
  CONSTRAINT customer_open_items_ck CHECK (open_items >= 0));
CREATE INDEX customer_unpaid_ix ON customer (company_id, unpaid_late_fees);

ALTER TABLE notification_queue DROP CONSTRAINT notification_queue_kind_ck;
ALTER TABLE notification_queue ADD CONSTRAINT notification_queue_kind_ck CHECK (kind IN
  ('RESERVATION_CONFIRMED', 'RESERVATION_READY', 'DUE_REMINDER', 'OVERDUE', 'ACCOUNT_ACTIVATION'));

@@../03_packages/pkg_rental.pkb
@@../03_packages/pkg_maintenance.sql
GRANT EXECUTE ON pkg_maintenance TO role_app_admin;
@@../04_triggers.sql
@@../05_views.sql

-- the existing rows were written before the triggers: compute the totals once
DECLARE
  v_fixed NUMBER;
BEGIN
  v_fixed := pkg_maintenance.reconcile_customer_totals('Y');
  DBMS_OUTPUT.PUT_LINE('customers updated: ' || v_fixed);
  DBMS_SCHEDULER.CREATE_JOB(
    job_name        => 'CINERENT_RECONCILE_TOTALS',
    job_type        => 'PLSQL_BLOCK',
    job_action      => 'DECLARE n NUMBER; BEGIN n := pkg_maintenance.reconcile_customer_totals(''Y''); COMMIT; END;',
    start_date      => SYSTIMESTAMP,
    repeat_interval => 'FREQ=DAILY; BYHOUR=3; BYMINUTE=30',
    enabled         => TRUE,
    comments        => 'ZBD 12.5: check and repair of the denormalised customer totals');
  COMMIT;
END;
/
EXIT
