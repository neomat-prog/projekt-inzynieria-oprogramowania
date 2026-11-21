-- =============================================================================
-- CineRent – tests/_install.sql
-- Compiles the utPLSQL test packages. Run as CINERENT after utPLSQL is installed.
-- Run the tests with:  EXEC ut.run('cinerent');   or  @tests/_run.sql
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
@@test_pkg_rental.pks
@@test_pkg_rental.pkb
