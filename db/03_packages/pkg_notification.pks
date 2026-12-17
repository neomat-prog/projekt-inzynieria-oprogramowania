-- =============================================================================
-- CineRent – 03_packages/pkg_notification.pks
-- Outgoing e-mails (FR-27). Messages for customers are in Polish.
-- =============================================================================
CREATE OR REPLACE PACKAGE pkg_notification AS
  PROCEDURE enqueue (p_customer_id IN NUMBER,
                     p_kind        IN VARCHAR2,
                     p_subject     IN VARCHAR2,
                     p_body        IN VARCHAR2);

  PROCEDURE reservation_confirmed (p_reservation_id IN NUMBER);
  PROCEDURE reservation_ready (p_reservation_id IN NUMBER);

  -- scheduler job: reminder one day before the due date and notice of overdue items
  PROCEDURE queue_due_reminders;

  -- used by notification-service
  FUNCTION next_batch (p_limit IN NUMBER DEFAULT 50) RETURN SYS_REFCURSOR;
  PROCEDURE mark_sent (p_notification_id IN NUMBER);
END pkg_notification;
/
