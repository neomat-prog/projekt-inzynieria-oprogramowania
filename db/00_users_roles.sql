-- =============================================================================
-- CineRent – 00_users_roles.sql
-- Tablespace, password profile, schema owner, application accounts and roles.
-- Run as SYS (AS SYSDBA) connected to the pluggable database, e.g. FREEPDB1:
--   sqlplus sys/<pwd>@//localhost:1521/FREEPDB1 as sysdba @00_users_roles.sql <owner_pwd> <app_pwd> <reports_pwd>
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET VERIFY OFF
SET SERVEROUTPUT ON

DEFINE owner_pwd   = '&1'
DEFINE app_pwd     = '&2'
DEFINE reports_pwd = '&3'

-- -----------------------------------------------------------------------------
-- Tablespace in the same directory as the datafiles of this PDB
-- -----------------------------------------------------------------------------
DECLARE
  v_dir VARCHAR2(512);
BEGIN
  SELECT SUBSTR(file_name, 1, INSTR(file_name, '/', -1))
    INTO v_dir
    FROM dba_data_files
   WHERE tablespace_name = 'SYSTEM'
     AND ROWNUM = 1;

  EXECUTE IMMEDIATE 'CREATE BIGFILE TABLESPACE cinerent_data DATAFILE '''
    || v_dir || 'cinerent_data01.dbf'' SIZE 100M AUTOEXTEND ON NEXT 50M MAXSIZE 4G';
END;
/

-- -----------------------------------------------------------------------------
-- Password profile for technical accounts (ZBD 4.5): locked after 5 failed
-- logins, password changed every 90 days
-- -----------------------------------------------------------------------------
CREATE PROFILE cinerent_app_profile LIMIT
  FAILED_LOGIN_ATTEMPTS 5
  PASSWORD_LOCK_TIME    1/24
  PASSWORD_LIFE_TIME    90
  SESSIONS_PER_USER     UNLIMITED;

-- -----------------------------------------------------------------------------
-- Schema owner: owns all objects, runs scheduler jobs, is not used by the app
-- -----------------------------------------------------------------------------
CREATE USER cinerent IDENTIFIED BY "&owner_pwd"
  DEFAULT TABLESPACE cinerent_data
  QUOTA UNLIMITED ON cinerent_data;

GRANT CREATE SESSION, CREATE TABLE, CREATE VIEW, CREATE SEQUENCE, CREATE PROCEDURE,
      CREATE TRIGGER, CREATE TYPE, CREATE MATERIALIZED VIEW, CREATE JOB, CREATE SYNONYM
   TO cinerent;
GRANT CREATE ANY CONTEXT TO cinerent;
GRANT EXECUTE ON sys.dbms_rls     TO cinerent;
GRANT EXECUTE ON sys.dbms_session TO cinerent;
-- Oracle Text (catalogue search, NFR-01) and Unified Auditing policies (FR-30).
-- No comments after ';' here: SQL*Plus then skips the statement silently.
GRANT CTXAPP      TO cinerent;
GRANT AUDIT_ADMIN TO cinerent;

-- -----------------------------------------------------------------------------
-- Roles (least privilege, ZBD section 6.5)
-- -----------------------------------------------------------------------------
CREATE ROLE role_clerk;
CREATE ROLE role_manager;
CREATE ROLE role_reports;
CREATE ROLE role_app_admin;

-- -----------------------------------------------------------------------------
-- Application account: only EXECUTE on packages and SELECT on views
-- -----------------------------------------------------------------------------
CREATE USER cinerent_app IDENTIFIED BY "&app_pwd" PROFILE cinerent_app_profile;
GRANT CREATE SESSION TO cinerent_app;
GRANT role_clerk, role_manager, role_app_admin TO cinerent_app;

-- Read-only account for reporting tools
CREATE USER cinerent_reports IDENTIFIED BY "&reports_pwd" PROFILE cinerent_app_profile;
GRANT CREATE SESSION TO cinerent_reports;
GRANT role_reports TO cinerent_reports;

-- The application and reporting accounts work in the CINERENT schema without prefixes
CREATE OR REPLACE TRIGGER cinerent_logon_trg
  AFTER LOGON ON DATABASE
  WHEN (USER IN ('CINERENT_APP', 'CINERENT_REPORTS'))
BEGIN
  EXECUTE IMMEDIATE 'ALTER SESSION SET CURRENT_SCHEMA = CINERENT';
END;
/

BEGIN
  DBMS_OUTPUT.PUT_LINE('00_users_roles: OK');
END;
/
