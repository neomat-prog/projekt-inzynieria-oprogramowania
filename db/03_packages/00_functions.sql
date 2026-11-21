-- =============================================================================
-- CineRent – 03_packages/00_functions.sql
-- Helper functions for rental rules RB-04 (period) and the rental fee.
-- =============================================================================

-- RB-04: the due date is the last day without a late fee
CREATE OR REPLACE FUNCTION fn_due_date (
  p_rented_at   IN DATE,
  p_rental_days IN NUMBER
) RETURN DATE DETERMINISTIC IS
BEGIN
  RETURN TRUNC(p_rented_at) + p_rental_days;
END fn_due_date;
/

-- Fee for one copy for the whole rental period of the given price list row
CREATE OR REPLACE FUNCTION fn_rental_fee (
  p_price_list_id IN NUMBER
) RETURN NUMBER IS
  v_fee NUMBER(10,2);
BEGIN
  SELECT daily_rate * rental_days
    INTO v_fee
    FROM price_list
   WHERE price_list_id = p_price_list_id;
  RETURN v_fee;
END fn_rental_fee;
/
