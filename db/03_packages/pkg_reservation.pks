-- =============================================================================
-- CineRent – 03_packages/pkg_reservation.pks
-- Reservations, the waiting queue and expiry (RB-06, RB-07, FR-17 … FR-20).
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_reservation AS
  e_limit_exceeded  CONSTANT PLS_INTEGER := -20011;
  e_blocked         CONSTANT PLS_INTEGER := -20015;
  e_not_found       CONSTANT PLS_INTEGER := -20016;
  e_invalid_state   CONSTANT PLS_INTEGER := -20020;

  -- FR-17: returns the reservation id; READY at once if a copy is free in the store
  FUNCTION reserve (p_customer_id IN NUMBER,
                    p_movie_id    IN NUMBER,
                    p_store_id    IN NUMBER,
                    p_format_code IN VARCHAR2 DEFAULT NULL) RETURN NUMBER;

  -- FR-20
  PROCEDURE cancel (p_reservation_id IN NUMBER);

  -- FR-18: gives the copy to the first PENDING reservation; TRUE if assigned.
  -- The caller sets the copy status (RESERVED or AVAILABLE).
  FUNCTION assign_copy (p_copy_id     IN NUMBER,
                        p_movie_id    IN NUMBER,
                        p_store_id    IN NUMBER,
                        p_format_code IN VARCHAR2) RETURN BOOLEAN;

  -- RB-07: READY reservations expire 48 hours after notification (scheduler job)
  PROCEDURE expire_reservations;
END pkg_reservation;
/
