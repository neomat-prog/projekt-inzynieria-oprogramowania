-- =============================================================================
-- CineRent – tests/test_pkg_rental.pks
-- utPLSQL tests of PKG_RENTAL, PKG_RESERVATION and triggers (IP report 9.5).
-- Each test runs in its own savepoint and is rolled back by utPLSQL.
-- Concurrency (TC-04, TC-08 in two sessions) and VPD isolation (TC-06) are
-- tested from rental-service (RentalScenariosIT) because they need two sessions
-- and the application account.
-- =============================================================================
CREATE OR REPLACE PACKAGE test_pkg_rental AS
  --%suite(PKG_RENTAL – check-out and check-in)
  --%rollback(auto)

  --%beforeeach
  PROCEDURE setup_fixture;

  --%test(TC-01 Check-out of two available copies)
  PROCEDURE tc01_check_out_two_copies;

  --%test(TC-02 Sixth copy over the limit is refused)
  --%throws(-20011)
  PROCEDURE tc02_limit_exceeded;

  --%test(TC-03 Customer with an unpaid late fee is refused)
  --%throws(-20012)
  PROCEDURE tc03_unpaid_late_fee;

  --%test(TC-05 Return 3 days late in another store of the company)
  PROCEDURE tc05_late_return_other_store;

  --%test(TC-07 Return on the due date costs nothing, one day later one day - BUG-04)
  PROCEDURE tc07_return_on_due_date;

  --%test(TC-08 Three copies in one call over the limit - no ORA-04091, nothing saved - BUG-05)
  PROCEDURE tc08_limit_in_one_call;

  --%test(RB-09 Movie rated 18 is not given to a 17-year-old)
  --%throws(-20013)
  PROCEDURE rb09_age_rating;

  --%test(UC-02 3b Copy reserved for another customer is refused)
  --%throws(-20014)
  PROCEDURE uc02_reserved_for_other;

  --%test(UC-02 Reserved copy given to its customer fulfils the reservation)
  PROCEDURE uc02_reservation_fulfilled;

  --%test(FR-18 Returned copy goes to the first waiting reservation)
  PROCEDURE fr18_return_assigns_reservation;

  --%test(RB-02 Status history is written for every change)
  PROCEDURE rb02_status_history;

  --%test(RB-12 Consent history cannot be changed)
  --%throws(-20024)
  PROCEDURE rb12_consent_immutable;

  --%test(RB-13 Cycle in the genre hierarchy is refused)
  --%throws(-20025)
  PROCEDURE rb13_genre_cycle;
END test_pkg_rental;
/
