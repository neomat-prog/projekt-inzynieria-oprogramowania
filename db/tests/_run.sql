-- Runs all utPLSQL tests of the schema; the exit code is non-zero when a test fails.
-- Usage (as CINERENT):  sqlplus cinerent/<pwd>@//localhost:1521/FREEPDB1 @tests/_run.sql
SET SERVEROUTPUT ON SIZE UNLIMITED
SET LINESIZE 200
WHENEVER SQLERROR EXIT SQL.SQLCODE
DECLARE
  v_failed BOOLEAN := FALSE;
BEGIN
  FOR r IN (SELECT column_value AS line FROM TABLE(ut.run(USER))) LOOP
    DBMS_OUTPUT.PUT_LINE(r.line);
    IF REGEXP_LIKE(r.line, '^[0-9]+ tests?, [1-9][0-9]* failed')
       OR REGEXP_LIKE(r.line, '^[0-9]+ tests?, [0-9]+ failed, [1-9][0-9]* errored') THEN
      v_failed := TRUE;
    END IF;
  END LOOP;
  IF v_failed THEN
    RAISE_APPLICATION_ERROR(-20998, 'utPLSQL: some tests failed');
  END IF;
END;
/
EXIT
