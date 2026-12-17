-- =============================================================================
-- CineRent – 02_security.sql
-- Application context RENTAL_CTX, Virtual Private Database policies (RB-11)
-- and Unified Auditing (FR-30). Run as the schema owner CINERENT.
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

-- -----------------------------------------------------------------------------
-- Application context: the company of the current request
-- -----------------------------------------------------------------------------
CREATE OR REPLACE PACKAGE rental_ctx_pkg AS
  -- called by the services on every connection taken from the pool
  PROCEDURE set_company (p_company_id IN NUMBER);
  PROCEDURE clear_context;
END rental_ctx_pkg;
/

CREATE OR REPLACE PACKAGE BODY rental_ctx_pkg AS
  PROCEDURE set_company (p_company_id IN NUMBER) IS
  BEGIN
    IF p_company_id IS NULL THEN
      clear_context;
    ELSE
      DBMS_SESSION.SET_CONTEXT('RENTAL_CTX', 'COMPANY_ID', TO_CHAR(p_company_id));
    END IF;
  END set_company;

  PROCEDURE clear_context IS
  BEGIN
    DBMS_SESSION.CLEAR_CONTEXT('RENTAL_CTX', NULL, 'COMPANY_ID');
  END clear_context;
END rental_ctx_pkg;
/

CREATE OR REPLACE CONTEXT rental_ctx USING rental_ctx_pkg;

GRANT EXECUTE ON rental_ctx_pkg TO role_clerk, role_manager, role_reports, role_app_admin;

-- -----------------------------------------------------------------------------
-- VPD policy function.
-- The schema owner (install scripts, scheduler jobs) sees all rows; every other
-- session sees only the rows of the company set in RENTAL_CTX. Without a
-- context the predicate is false, so a forgotten context returns no rows
-- instead of the data of all companies.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_company_policy (
  p_schema IN VARCHAR2,
  p_object IN VARCHAR2
) RETURN VARCHAR2 IS
BEGIN
  IF SYS_CONTEXT('USERENV', 'SESSION_USER') = p_schema THEN
    RETURN NULL;
  END IF;
  RETURN 'company_id = TO_NUMBER(SYS_CONTEXT(''RENTAL_CTX'', ''COMPANY_ID''))';
END fn_company_policy;
/

DECLARE
  TYPE t_names IS TABLE OF VARCHAR2(128);
  v_tables t_names := t_names(
    'STORE', 'EMPLOYEE', 'CUSTOMER', 'CUSTOMER_PHONE', 'CUSTOMER_CONSENT',
    'MEDIA_COPY', 'MEDIA_COPY_STATUS_HIST', 'MEDIA_COPY_STORE_HIST', 'PRICE_LIST',
    'RESERVATION', 'RENTAL', 'RENTAL_ITEM', 'PAYMENT');
  -- COMPANY, USER_ACCOUNT and NOTIFICATION_QUEUE have no policy: the application
  -- has no grant on them and reaches them only through definer-rights packages
  -- (PKG_PLATFORM, PKG_ACCOUNT, PKG_NOTIFICATION).
BEGIN
  FOR i IN 1 .. v_tables.COUNT LOOP
    DBMS_RLS.ADD_POLICY(
      object_schema   => SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA'),
      object_name     => v_tables(i),
      policy_name     => LOWER(v_tables(i)) || '_company_pol',
      function_schema => SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA'),
      policy_function => 'FN_COMPANY_POLICY',
      statement_types => 'SELECT,INSERT,UPDATE,DELETE',
      update_check    => TRUE,
      -- DYNAMIC: the predicate depends on the session user, so it must not be cached
      policy_type     => DBMS_RLS.DYNAMIC);
  END LOOP;
END;
/

-- -----------------------------------------------------------------------------
-- Unified Auditing: who changed customers, prices and rentals (FR-30)
-- -----------------------------------------------------------------------------
DECLARE
  v_schema VARCHAR2(128) := SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA');
BEGIN
  EXECUTE IMMEDIATE 'CREATE AUDIT POLICY cinerent_changes_pol ACTIONS '
    || 'UPDATE ON ' || v_schema || '.customer, '
    || 'DELETE ON ' || v_schema || '.customer, '
    || 'INSERT ON ' || v_schema || '.price_list, '
    || 'INSERT ON ' || v_schema || '.rental, '
    || 'UPDATE ON ' || v_schema || '.rental_item, '
    || 'INSERT ON ' || v_schema || '.payment';
  EXECUTE IMMEDIATE 'AUDIT POLICY cinerent_changes_pol';
END;
/

-- Failed logins of every account (ZBD 4.5)
CREATE AUDIT POLICY cinerent_failed_logon_pol ACTIONS LOGON;
AUDIT POLICY cinerent_failed_logon_pol WHENEVER NOT SUCCESSFUL;

BEGIN
  DBMS_OUTPUT.PUT_LINE('02_security: OK');
END;
/
