-- =============================================================================
-- CineRent – 03_packages/pkg_rental.pks
-- Check-out, check-in and extension of rentals (RB-03 … RB-09).
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_rental AS
  -- error codes returned to the application
  e_not_available   CONSTANT PLS_INTEGER := -20010;
  e_limit_exceeded  CONSTANT PLS_INTEGER := -20011;
  e_unpaid_balance  CONSTANT PLS_INTEGER := -20012;
  e_age_rating      CONSTANT PLS_INTEGER := -20013;
  e_reserved        CONSTANT PLS_INTEGER := -20014;  -- reserved for another customer
  e_blocked         CONSTANT PLS_INTEGER := -20015;  -- customer blocked by a manager
  e_not_found       CONSTANT PLS_INTEGER := -20016;  -- customer or copy not found
  e_not_rented      CONSTANT PLS_INTEGER := -20017;  -- copy has no open rental item
  e_no_price        CONSTANT PLS_INTEGER := -20018;  -- no price list for the copy
  e_cannot_extend   CONSTANT PLS_INTEGER := -20019;  -- a reservation waits for the movie

  -- schema type: CREATE TYPE t_barcodes AS TABLE OF VARCHAR2(20);

  -- RB-03..RB-09: check out several copies in one transaction
  FUNCTION check_out (p_customer_id IN NUMBER,
                      p_employee_id IN NUMBER,
                      p_store_id    IN NUMBER,
                      p_barcodes    IN t_barcodes) RETURN NUMBER; -- rental id

  -- RB-05: return in any store of the company, returns the late fee
  FUNCTION check_in (p_barcode  IN VARCHAR2,
                     p_store_id IN NUMBER,
                     p_damaged  IN BOOLEAN DEFAULT FALSE) RETURN NUMBER;

  PROCEDURE extend (p_rental_id IN NUMBER, p_copy_id IN NUMBER);
END pkg_rental;
/
