-- =============================================================================
-- CineRent – 03_packages/pkg_notification.pkb
-- =============================================================================
CREATE OR REPLACE PACKAGE BODY pkg_notification AS

  PROCEDURE enqueue (p_customer_id IN NUMBER,
                     p_kind        IN VARCHAR2,
                     p_subject     IN VARCHAR2,
                     p_body        IN VARCHAR2) IS
  BEGIN
    INSERT INTO notification_queue (company_id, customer_id, kind, recipient, subject, body)
    SELECT company_id, customer_id, p_kind, email, p_subject, p_body
      FROM customer
     WHERE customer_id = p_customer_id;
  END enqueue;

  PROCEDURE reservation_message (p_reservation_id IN NUMBER, p_kind IN VARCHAR2) IS
  BEGIN
    FOR r IN (SELECT re.customer_id, m.title, s.name AS store_name, re.notified_at
                FROM reservation re
                JOIN movie m ON m.movie_id = re.movie_id
                JOIN store s ON s.store_id = re.store_id
               WHERE re.reservation_id = p_reservation_id) LOOP
      IF p_kind = 'RESERVATION_READY' THEN
        enqueue(r.customer_id, p_kind,
                'Film „' || r.title || '” czeka na odbiór',
                'Zarezerwowany film „' || r.title || '” czeka w punkcie ' || r.store_name
                || '. Odbierz go do ' || TO_CHAR(r.notified_at + INTERVAL '48' HOUR, 'DD.MM.YYYY HH24:MI') || '.');
      ELSE
        enqueue(r.customer_id, p_kind,
                'Potwierdzenie rezerwacji filmu „' || r.title || '”',
                'Przyjęliśmy rezerwację filmu „' || r.title || '” z odbiorem w punkcie ' || r.store_name
                || '. Napiszemy, gdy film będzie gotowy do odbioru.');
      END IF;
    END LOOP;
  END reservation_message;

  PROCEDURE reservation_confirmed (p_reservation_id IN NUMBER) IS
  BEGIN
    reservation_message(p_reservation_id, 'RESERVATION_CONFIRMED');
  END reservation_confirmed;

  PROCEDURE reservation_ready (p_reservation_id IN NUMBER) IS
  BEGIN
    reservation_message(p_reservation_id, 'RESERVATION_READY');
  END reservation_ready;

  PROCEDURE queue_due_reminders IS
  BEGIN
    FOR r IN (SELECT re.customer_id, m.title, ri.due_date
                FROM rental_item ri
                JOIN rental re ON re.rental_id = ri.rental_id
                JOIN media_copy mc ON mc.copy_id = ri.copy_id
                JOIN movie m ON m.movie_id = mc.movie_id
               WHERE ri.returned_at IS NULL
                 AND ri.due_date = TRUNC(SYSDATE) + 1) LOOP
      enqueue(r.customer_id, 'DUE_REMINDER',
              'Jutro mija termin zwrotu filmu „' || r.title || '”',
              'Przypominamy: termin zwrotu filmu „' || r.title || '” mija '
              || TO_CHAR(r.due_date, 'DD.MM.YYYY') || '. Film możesz oddać w dowolnym punkcie.');
    END LOOP;

    FOR r IN (SELECT re.customer_id, m.title, ri.due_date
                FROM rental_item ri
                JOIN rental re ON re.rental_id = ri.rental_id
                JOIN media_copy mc ON mc.copy_id = ri.copy_id
                JOIN movie m ON m.movie_id = mc.movie_id
               WHERE ri.returned_at IS NULL
                 AND ri.due_date = TRUNC(SYSDATE) - 1) LOOP
      enqueue(r.customer_id, 'OVERDUE',
              'Minął termin zwrotu filmu „' || r.title || '”',
              'Termin zwrotu filmu „' || r.title || '” minął ' || TO_CHAR(r.due_date, 'DD.MM.YYYY')
              || '. Za każdą rozpoczętą dobę naliczana jest kara zgodnie z cennikiem.');
    END LOOP;
  END queue_due_reminders;

  FUNCTION next_batch (p_limit IN NUMBER DEFAULT 50) RETURN SYS_REFCURSOR IS
    v_cur SYS_REFCURSOR;
  BEGIN
    OPEN v_cur FOR
      SELECT notification_id, recipient, subject, body
        FROM notification_queue
       WHERE sent_at IS NULL
       ORDER BY created_at, notification_id
       FETCH FIRST p_limit ROWS ONLY;
    RETURN v_cur;
  END next_batch;

  PROCEDURE mark_sent (p_notification_id IN NUMBER) IS
  BEGIN
    UPDATE notification_queue
       SET sent_at = SYSTIMESTAMP
     WHERE notification_id = p_notification_id;
  END mark_sent;

END pkg_notification;
/
