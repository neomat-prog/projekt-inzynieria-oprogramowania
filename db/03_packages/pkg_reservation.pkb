-- =============================================================================
-- CineRent – 03_packages/pkg_reservation.pkb
-- =============================================================================
CREATE OR REPLACE PACKAGE BODY pkg_reservation AS

  FUNCTION assign_copy (p_copy_id     IN NUMBER,
                        p_movie_id    IN NUMBER,
                        p_store_id    IN NUMBER,
                        p_format_code IN VARCHAR2) RETURN BOOLEAN IS
    CURSOR c_queue IS
      SELECT reservation_id
        FROM reservation
       WHERE movie_id = p_movie_id
         AND store_id = p_store_id
         AND status = 'PENDING'
         AND (format_code IS NULL OR format_code = p_format_code)
       ORDER BY reserved_at, reservation_id
         FOR UPDATE SKIP LOCKED;
    v_reservation_id reservation.reservation_id%TYPE;
  BEGIN
    OPEN c_queue;
    FETCH c_queue INTO v_reservation_id;
    IF c_queue%NOTFOUND THEN
      CLOSE c_queue;
      RETURN FALSE;
    END IF;
    CLOSE c_queue;

    UPDATE reservation
       SET status = 'READY',
           copy_id = p_copy_id,
           notified_at = SYSTIMESTAMP
     WHERE reservation_id = v_reservation_id;

    pkg_notification.reservation_ready(v_reservation_id);
    RETURN TRUE;
  END assign_copy;

  -- gives a released copy to the next reservation or puts it back on the shelf
  PROCEDURE release_copy (p_copy_id IN NUMBER) IS
    v_movie_id    media_copy.movie_id%TYPE;
    v_store_id    media_copy.store_id%TYPE;
    v_format_code media_copy.format_code%TYPE;
    v_assigned    BOOLEAN;
  BEGIN
    SELECT movie_id, store_id, format_code
      INTO v_movie_id, v_store_id, v_format_code
      FROM media_copy
     WHERE copy_id = p_copy_id
       FOR UPDATE;

    v_assigned := assign_copy(p_copy_id, v_movie_id, v_store_id, v_format_code);

    UPDATE media_copy
       SET status = CASE WHEN v_assigned THEN 'RESERVED' ELSE 'AVAILABLE' END
     WHERE copy_id = p_copy_id
       AND status = 'RESERVED';
  END release_copy;

  FUNCTION reserve (p_customer_id IN NUMBER,
                    p_movie_id    IN NUMBER,
                    p_store_id    IN NUMBER,
                    p_format_code IN VARCHAR2 DEFAULT NULL) RETURN NUMBER IS
    v_limit          company.reservation_limit%TYPE;
    v_company_id     customer.company_id%TYPE;
    v_blocked        customer.is_blocked%TYPE;
    v_active         PLS_INTEGER;
    v_reservation_id reservation.reservation_id%TYPE;
    v_copy_id        media_copy.copy_id%TYPE;
    CURSOR c_free IS
      SELECT copy_id
        FROM media_copy
       WHERE movie_id = p_movie_id
         AND store_id = p_store_id
         AND status = 'AVAILABLE'
         AND (p_format_code IS NULL OR format_code = p_format_code)
       ORDER BY copy_id
         FOR UPDATE SKIP LOCKED;
  BEGIN
    BEGIN
      -- RB-06: the customer row lock serialises concurrent reservations
      SELECT c.reservation_limit, cu.company_id, cu.is_blocked
        INTO v_limit, v_company_id, v_blocked
        FROM customer cu
        JOIN company c ON c.company_id = cu.company_id
       WHERE cu.customer_id = p_customer_id
         FOR UPDATE OF cu.is_blocked WAIT 5;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_found, 'Customer not found: ' || p_customer_id);
    END;

    IF v_blocked = 'Y' THEN
      RAISE_APPLICATION_ERROR(e_blocked, 'Customer is blocked');
    END IF;

    SELECT COUNT(*)
      INTO v_active
      FROM reservation
     WHERE customer_id = p_customer_id
       AND status IN ('PENDING', 'READY');

    IF v_active >= v_limit THEN
      RAISE_APPLICATION_ERROR(e_limit_exceeded,
        'Reservation limit exceeded (' || v_limit || ')');
    END IF;

    INSERT INTO reservation (company_id, customer_id, movie_id, store_id, format_code)
    VALUES (v_company_id, p_customer_id, p_movie_id, p_store_id, p_format_code)
    RETURNING reservation_id INTO v_reservation_id;

    OPEN c_free;
    FETCH c_free INTO v_copy_id;
    IF c_free%FOUND THEN
      UPDATE reservation
         SET status = 'READY',
             copy_id = v_copy_id,
             notified_at = SYSTIMESTAMP
       WHERE reservation_id = v_reservation_id;
      UPDATE media_copy
         SET status = 'RESERVED'
       WHERE copy_id = v_copy_id;
      pkg_notification.reservation_ready(v_reservation_id);
    ELSE
      pkg_notification.reservation_confirmed(v_reservation_id);
    END IF;
    CLOSE c_free;

    RETURN v_reservation_id;
  END reserve;

  PROCEDURE cancel (p_reservation_id IN NUMBER) IS
    v_status  reservation.status%TYPE;
    v_copy_id reservation.copy_id%TYPE;
  BEGIN
    BEGIN
      SELECT status, copy_id
        INTO v_status, v_copy_id
        FROM reservation
       WHERE reservation_id = p_reservation_id
         FOR UPDATE;
    EXCEPTION
      WHEN NO_DATA_FOUND THEN
        RAISE_APPLICATION_ERROR(e_not_found, 'Reservation not found: ' || p_reservation_id);
    END;

    IF v_status NOT IN ('PENDING', 'READY') THEN
      RAISE_APPLICATION_ERROR(e_invalid_state, 'Reservation cannot be cancelled (' || v_status || ')');
    END IF;

    UPDATE reservation
       SET status = 'CANCELLED'
     WHERE reservation_id = p_reservation_id;

    IF v_status = 'READY' THEN
      release_copy(v_copy_id);
    END IF;
  END cancel;

  PROCEDURE expire_reservations IS
  BEGIN
    FOR r IN (SELECT reservation_id, copy_id
                FROM reservation
               WHERE status = 'READY'
                 AND notified_at < SYSTIMESTAMP - INTERVAL '48' HOUR
                 FOR UPDATE SKIP LOCKED) LOOP
      UPDATE reservation
         SET status = 'EXPIRED'
       WHERE reservation_id = r.reservation_id;
      release_copy(r.copy_id);
    END LOOP;
  END expire_reservations;

END pkg_reservation;
/
