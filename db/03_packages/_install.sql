-- =============================================================================
-- CineRent – 03_packages/_install.sql
-- Compiles functions and packages in dependency order and grants EXECUTE to roles.
-- Run as CINERENT from the db/ directory: @03_packages/_install.sql
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

@@00_functions.sql
@@pkg_notification.pks
@@pkg_reservation.pks
@@pkg_rental.pks
@@pkg_customer.pks
@@pkg_notification.pkb
@@pkg_reservation.pkb
@@pkg_rental.pkb
@@pkg_customer.pkb
@@pkg_payment.sql
@@pkg_inventory.sql
@@pkg_platform.sql
@@pkg_maintenance.sql

-- fail the installation if anything is invalid
DECLARE
  v_invalid PLS_INTEGER;
BEGIN
  SELECT COUNT(*) INTO v_invalid FROM user_objects WHERE status = 'INVALID';
  IF v_invalid > 0 THEN
    FOR r IN (SELECT name, type, line, position, text FROM user_errors ORDER BY name, sequence) LOOP
      DBMS_OUTPUT.PUT_LINE(r.type || ' ' || r.name || ' ' || r.line || ':' || r.position || ' ' || r.text);
    END LOOP;
    RAISE_APPLICATION_ERROR(-20999, v_invalid || ' invalid objects after 03_packages');
  END IF;
END;
/

-- ZBD section 6.5: the application writes only through packages
GRANT EXECUTE ON pkg_customer    TO role_clerk, role_manager, role_app_admin;
GRANT EXECUTE ON pkg_rental      TO role_clerk, role_manager, role_app_admin;
GRANT EXECUTE ON pkg_reservation TO role_clerk, role_manager, role_app_admin;
GRANT EXECUTE ON pkg_payment     TO role_clerk, role_manager, role_app_admin;
GRANT EXECUTE ON pkg_inventory   TO role_manager, role_app_admin;
GRANT EXECUTE ON pkg_platform    TO role_app_admin;
GRANT EXECUTE ON pkg_notification TO role_app_admin;
GRANT EXECUTE ON pkg_maintenance TO role_app_admin;

BEGIN
  DBMS_OUTPUT.PUT_LINE('03_packages: OK');
END;
/
