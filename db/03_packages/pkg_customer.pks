-- =============================================================================
-- CineRent – 03_packages/pkg_customer.pks
-- Customers, cards, GDPR consents and anonymisation (FR-10 … FR-14, RB-12).
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_customer AS
  e_too_young        CONSTANT PLS_INTEGER := -20021;
  e_cannot_anonymize CONSTANT PLS_INTEGER := -20022;
  e_not_found        CONSTANT PLS_INTEGER := -20016;

  min_registration_age CONSTANT PLS_INTEGER := 16;

  -- FR-10, FR-11, FR-12: returns the customer id; TERMS and PRIVACY are mandatory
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
                         p_company_id   IN NUMBER   DEFAULT NULL) RETURN NUMBER;

  -- FR-12: every decision is a new row of CUSTOMER_CONSENT
  PROCEDURE record_consent (p_customer_id  IN NUMBER,
                            p_consent_type IN VARCHAR2,
                            p_granted      IN VARCHAR2,
                            p_source       IN VARCHAR2);

  -- FR-14: manual block and unblock by a manager
  PROCEDURE set_blocked (p_customer_id IN NUMBER, p_blocked IN VARCHAR2);

  -- RB-12: personal data replaced, history of rentals kept
  PROCEDURE anonymize (p_customer_id IN NUMBER);
END pkg_customer;
/
