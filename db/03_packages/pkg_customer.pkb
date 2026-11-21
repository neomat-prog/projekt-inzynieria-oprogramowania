-- =============================================================================
-- CineRent – 03_packages/pkg_customer.pkb
-- =============================================================================
CREATE OR REPLACE PACKAGE BODY pkg_customer AS

  FUNCTION add_customer (p_first_name   IN VARCHAR2,
                         p_last_name    IN VARCHAR2,
                         p_email        IN VARCHAR2,
                         p_birth_date   IN DATE,
                         p_street       IN VARCHAR2 DEFAULT NULL,
                         p_postal_code  IN VARCHAR2 DEFAULT NULL,
                         p_city         IN VARCHAR2 DEFAULT NULL,
                         p_phone        IN VARCHAR2 DEFAULT NULL,
                         p_phone_type   IN VARCHAR2 DEFAULT 'MOBILE',
                         p_marketing    IN VARCHAR2 DEFAULT 'N',
                         p_source       IN VARCHAR2 DEFAULT 'STORE',
                         p_company_id   IN NUMBER   DEFAULT NULL) RETURN NUMBER IS
    v_company_id  customer.company_id%TYPE :=
      NVL(p_company_id, TO_NUMBER(SYS_CONTEXT('RENTAL_CTX', 'COMPANY_ID')));
    v_customer_id customer.customer_id%TYPE;
    v_now         TIMESTAMP := SYSTIMESTAMP;
  BEGIN
    IF MONTHS_BETWEEN(TRUNC(SYSDATE), TRUNC(p_birth_date)) / 12 < min_registration_age THEN
      RAISE_APPLICATION_ERROR(e_too_young,
        'Customer must be at least ' || min_registration_age || ' years old');
    END IF;

    INSERT INTO customer (company_id, card_no, first_name, last_name, email, birth_date,
                          street, postal_code, city)
    VALUES (v_company_id, 'K' || card_no_seq.NEXTVAL, p_first_name, p_last_name,
            LOWER(TRIM(p_email)), TRUNC(p_birth_date), p_street, p_postal_code, p_city)
    RETURNING customer_id INTO v_customer_id;

    IF p_phone IS NOT NULL THEN
      INSERT INTO customer_phone (customer_id, phone_number, company_id, phone_type)
      VALUES (v_customer_id, p_phone, v_company_id, p_phone_type);
    END IF;

    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v_customer_id, 'TERMS', v_now, v_company_id, 'Y', p_source);
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v_customer_id, 'PRIVACY', v_now, v_company_id, 'Y', p_source);
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v_customer_id, 'MARKETING', v_now, v_company_id, NVL(p_marketing, 'N'), p_source);

    RETURN v_customer_id;
  END add_customer;

  PROCEDURE record_consent (p_customer_id  IN NUMBER,
                            p_consent_type IN VARCHAR2,
                            p_granted      IN VARCHAR2,
                            p_source       IN VARCHAR2) IS
  BEGIN
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    SELECT customer_id, p_consent_type, SYSTIMESTAMP, company_id, p_granted, p_source
      FROM customer
     WHERE customer_id = p_customer_id;
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_not_found, 'Customer not found: ' || p_customer_id);
    END IF;
  END record_consent;

  PROCEDURE set_blocked (p_customer_id IN NUMBER, p_blocked IN VARCHAR2) IS
  BEGIN
    UPDATE customer
       SET is_blocked = p_blocked
     WHERE customer_id = p_customer_id;
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_not_found, 'Customer not found: ' || p_customer_id);
    END IF;
  END set_blocked;

  PROCEDURE anonymize (p_customer_id IN NUMBER) IS
    v_open    PLS_INTEGER;
    v_charged NUMBER;
    v_paid    NUMBER;
  BEGIN
    SELECT COUNT(*)
      INTO v_open
      FROM rental_item ri
      JOIN rental r ON r.rental_id = ri.rental_id
     WHERE r.customer_id = p_customer_id
       AND ri.returned_at IS NULL;

    SELECT NVL(SUM(ri.fee + ri.late_fee), 0)
      INTO v_charged
      FROM rental_item ri
      JOIN rental r ON r.rental_id = ri.rental_id
     WHERE r.customer_id = p_customer_id;

    SELECT NVL(SUM(p.amount), 0)
      INTO v_paid
      FROM payment p
      JOIN rental r ON r.rental_id = p.rental_id
     WHERE r.customer_id = p_customer_id;

    IF v_open > 0 OR v_charged > v_paid THEN
      RAISE_APPLICATION_ERROR(e_cannot_anonymize,
        'Customer has open rentals or an outstanding balance');
    END IF;

    UPDATE customer
       SET first_name  = 'Anonim',
           last_name   = 'Anonim',
           email       = 'anon-' || customer_id || '@invalid.local',
           birth_date  = TRUNC(birth_date, 'YYYY'),
           street      = NULL,
           postal_code = NULL,
           city        = NULL,
           is_blocked  = 'Y'
     WHERE customer_id = p_customer_id;
    IF SQL%ROWCOUNT = 0 THEN
      RAISE_APPLICATION_ERROR(e_not_found, 'Customer not found: ' || p_customer_id);
    END IF;

    DELETE FROM customer_phone WHERE customer_id = p_customer_id;
  END anonymize;

END pkg_customer;
/
