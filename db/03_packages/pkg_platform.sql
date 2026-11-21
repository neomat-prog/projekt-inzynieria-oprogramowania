-- =============================================================================
-- CineRent – 03_packages/pkg_platform.sql
-- Tenant companies of the SaaS platform, for the platform operator (FR-32).
-- COMPANY has no VPD policy; the application reads it only through this package.
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_platform AS
  FUNCTION list_companies RETURN SYS_REFCURSOR;

  FUNCTION create_company (p_tax_id            IN VARCHAR2,
                           p_name              IN VARCHAR2,
                           p_deployment_model  IN VARCHAR2 DEFAULT 'SHARED',
                           p_rental_limit      IN NUMBER   DEFAULT 5,
                           p_reservation_limit IN NUMBER   DEFAULT 3) RETURN NUMBER;

  -- limits of the company of the current context
  FUNCTION company_limits RETURN SYS_REFCURSOR;
END pkg_platform;
/

CREATE OR REPLACE PACKAGE BODY pkg_platform AS

  FUNCTION list_companies RETURN SYS_REFCURSOR IS
    v_cur SYS_REFCURSOR;
  BEGIN
    OPEN v_cur FOR
      SELECT c.company_id, c.tax_id, c.name, c.deployment_model,
             c.rental_limit, c.reservation_limit, c.created_on
        FROM company c
       ORDER BY c.name;
    RETURN v_cur;
  END list_companies;

  FUNCTION create_company (p_tax_id            IN VARCHAR2,
                           p_name              IN VARCHAR2,
                           p_deployment_model  IN VARCHAR2 DEFAULT 'SHARED',
                           p_rental_limit      IN NUMBER   DEFAULT 5,
                           p_reservation_limit IN NUMBER   DEFAULT 3) RETURN NUMBER IS
    v_id company.company_id%TYPE;
  BEGIN
    INSERT INTO company (tax_id, name, deployment_model, rental_limit, reservation_limit)
    VALUES (p_tax_id, p_name, p_deployment_model, p_rental_limit, p_reservation_limit)
    RETURNING company_id INTO v_id;
    RETURN v_id;
  END create_company;

  FUNCTION company_limits RETURN SYS_REFCURSOR IS
    v_cur SYS_REFCURSOR;
  BEGIN
    OPEN v_cur FOR
      SELECT company_id, name, rental_limit, reservation_limit
        FROM company
       WHERE company_id = TO_NUMBER(SYS_CONTEXT('RENTAL_CTX', 'COMPANY_ID'));
    RETURN v_cur;
  END company_limits;

END pkg_platform;
/
