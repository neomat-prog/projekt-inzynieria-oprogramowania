-- =============================================================================
-- CineRent – 03_packages/pkg_payment.sql
-- Payments for rentals and late fees (FR-25).
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_payment AS
  e_not_found CONSTANT PLS_INTEGER := -20016;

  FUNCTION pay (p_rental_id    IN NUMBER,
                p_amount       IN NUMBER,
                p_method       IN VARCHAR2,
                p_payment_type IN VARCHAR2) RETURN NUMBER;  -- payment id
END pkg_payment;
/

CREATE OR REPLACE PACKAGE BODY pkg_payment AS

  FUNCTION pay (p_rental_id    IN NUMBER,
                p_amount       IN NUMBER,
                p_method       IN VARCHAR2,
                p_payment_type IN VARCHAR2) RETURN NUMBER IS
    v_company_id rental.company_id%TYPE;
    v_payment_id payment.payment_id%TYPE;
  BEGIN
    BEGIN
      SELECT company_id INTO v_company_id FROM rental WHERE rental_id = p_rental_id;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_found, 'Rental not found: ' || p_rental_id);
    END;

    INSERT INTO payment (company_id, rental_id, amount, method, payment_type)
    VALUES (v_company_id, p_rental_id, p_amount, p_method, p_payment_type)
    RETURNING payment_id INTO v_payment_id;

    RETURN v_payment_id;
  END pay;

END pkg_payment;
/
