-- =============================================================================
-- CineRent – 06_jobs.sql
-- DBMS_SCHEDULER jobs (ZBD section 6.4). Jobs run as the schema owner, so the
-- VPD policies do not limit them to one company.
-- Run as the schema owner CINERENT.
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

BEGIN
  -- RB-07: READY reservations expire 48 hours after the notification
  DBMS_SCHEDULER.CREATE_JOB(
    job_name        => 'CINERENT_EXPIRE_RESERVATIONS',
    job_type        => 'PLSQL_BLOCK',
    job_action      => 'BEGIN pkg_reservation.expire_reservations; COMMIT; END;',
    start_date      => SYSTIMESTAMP,
    repeat_interval => 'FREQ=HOURLY; BYMINUTE=5',
    enabled         => TRUE,
    comments        => 'RB-07: expiry of reservations not collected within 48 h');

  -- FR-27: reminder one day before the due date, notice of overdue items
  DBMS_SCHEDULER.CREATE_JOB(
    job_name        => 'CINERENT_DUE_REMINDERS',
    job_type        => 'PLSQL_BLOCK',
    job_action      => 'BEGIN pkg_notification.queue_due_reminders; COMMIT; END;',
    start_date      => SYSTIMESTAMP,
    repeat_interval => 'FREQ=DAILY; BYHOUR=8; BYMINUTE=0',
    enabled         => TRUE,
    comments        => 'FR-27: e-mail reminders about due and overdue items');

  -- ZBD 12.5: the denormalised totals of CUSTOMER are checked against RENTAL_ITEM and PAYMENT
  DBMS_SCHEDULER.CREATE_JOB(
    job_name        => 'CINERENT_RECONCILE_TOTALS',
    job_type        => 'PLSQL_BLOCK',
    job_action      => 'DECLARE n NUMBER; BEGIN n := pkg_maintenance.reconcile_customer_totals(''Y''); COMMIT; END;',
    start_date      => SYSTIMESTAMP,
    repeat_interval => 'FREQ=DAILY; BYHOUR=3; BYMINUTE=30',
    enabled         => TRUE,
    comments        => 'ZBD 12.5: check and repair of the denormalised customer totals');
  DBMS_OUTPUT.PUT_LINE('06_jobs: OK');
END;
/
