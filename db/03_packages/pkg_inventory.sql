-- =============================================================================
-- CineRent – 03_packages/pkg_inventory.sql
-- Copies and price lists, for store managers (FR-06 … FR-08, FR-24, RB-10).
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_inventory AS
  e_not_found     CONSTANT PLS_INTEGER := -20016;
  e_invalid_state CONSTANT PLS_INTEGER := -20020;

  FUNCTION add_copy (p_barcode        IN VARCHAR2,
                     p_movie_id       IN NUMBER,
                     p_store_id       IN NUMBER,
                     p_format_code    IN VARCHAR2,
                     p_purchase_price IN NUMBER   DEFAULT NULL,
                     p_condition      IN VARCHAR2 DEFAULT 'NEW') RETURN NUMBER;

  -- FR-08: the location history is written by trigger media_copy_store_hist_trg
  PROCEDURE move_copy (p_copy_id IN NUMBER, p_store_id IN NUMBER);

  -- FR-07: repair, withdrawal, back on the shelf (not for rented or reserved copies)
  PROCEDURE set_status (p_copy_id IN NUMBER, p_status IN VARCHAR2);

  -- FR-24, RB-10: a new version of the price list; old versions stay
  FUNCTION add_price_version (p_format_code    IN VARCHAR2,
                              p_is_new_release IN VARCHAR2,
                              p_valid_from     IN DATE,
                              p_daily_rate     IN NUMBER,
                              p_daily_late_fee IN NUMBER,
                              p_rental_days    IN NUMBER,
                              p_company_id     IN NUMBER DEFAULT NULL) RETURN NUMBER;
END pkg_inventory;
/

CREATE OR REPLACE PACKAGE BODY pkg_inventory AS

  FUNCTION current_company (p_company_id IN NUMBER) RETURN NUMBER IS
  BEGIN
    RETURN NVL(p_company_id, TO_NUMBER(SYS_CONTEXT('RENTAL_CTX', 'COMPANY_ID')));
  END current_company;

  FUNCTION add_copy (p_barcode        IN VARCHAR2,
                     p_movie_id       IN NUMBER,
                     p_store_id       IN NUMBER,
                     p_format_code    IN VARCHAR2,
                     p_purchase_price IN NUMBER   DEFAULT NULL,
                     p_condition      IN VARCHAR2 DEFAULT 'NEW') RETURN NUMBER IS
    v_company_id store.company_id%TYPE;
    v_copy_id    media_copy.copy_id%TYPE;
  BEGIN
    BEGIN
      SELECT company_id INTO v_company_id FROM store WHERE store_id = p_store_id;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_found, 'Store not found: ' || p_store_id);
    END;

    INSERT INTO media_copy (company_id, barcode, movie_id, store_id, format_code,
                            purchase_price, condition)
    VALUES (v_company_id, UPPER(p_barcode), p_movie_id, p_store_id, p_format_code,
            p_purchase_price, p_condition)
    RETURNING copy_id INTO v_copy_id;
    RETURN v_copy_id;
  END add_copy;

  PROCEDURE move_copy (p_copy_id IN NUMBER, p_store_id IN NUMBER) IS
  BEGIN
    UPDATE media_copy
       SET store_id = p_store_id
     WHERE copy_id = p_copy_id
       AND status IN ('AVAILABLE', 'DAMAGED', 'IN_REPAIR');
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_invalid_state, 'Copy cannot be moved: ' || p_copy_id);
    END IF;
  END move_copy;

  PROCEDURE set_status (p_copy_id IN NUMBER, p_status IN VARCHAR2) IS
  BEGIN
    IF p_status NOT IN ('AVAILABLE', 'DAMAGED', 'IN_REPAIR', 'WITHDRAWN') THEN
      RAISE_APPLICATION_ERROR(e_invalid_state, 'Status set by rentals only: ' || p_status);
    END IF;
    UPDATE media_copy
       SET status = p_status
     WHERE copy_id = p_copy_id
       AND status NOT IN ('RENTED', 'RESERVED', 'WITHDRAWN');
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_invalid_state, 'Copy status cannot be changed: ' || p_copy_id);
    END IF;
  END set_status;

  FUNCTION add_price_version (p_format_code    IN VARCHAR2,
                              p_is_new_release IN VARCHAR2,
                              p_valid_from     IN DATE,
                              p_daily_rate     IN NUMBER,
                              p_daily_late_fee IN NUMBER,
                              p_rental_days    IN NUMBER,
                              p_company_id     IN NUMBER DEFAULT NULL) RETURN NUMBER IS
    v_id      price_list.price_list_id%TYPE;
    -- private function: SQL cannot call it (PLS-00231), so resolve it in PL/SQL first
    v_company price_list.company_id%TYPE := current_company(p_company_id);
  BEGIN
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from,
                            daily_rate, daily_late_fee, rental_days)
    VALUES (v_company, p_format_code, p_is_new_release, TRUNC(p_valid_from),
            p_daily_rate, p_daily_late_fee, p_rental_days)
    RETURNING price_list_id INTO v_id;
    RETURN v_id;
  END add_price_version;

END pkg_inventory;
/
