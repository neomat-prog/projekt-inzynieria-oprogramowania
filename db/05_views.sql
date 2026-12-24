-- =============================================================================
-- CineRent – 05_views.sql
-- Read model for the application and reports. VPD policies of the base tables
-- apply to every view, so each view shows only the data of the current company.
-- Run as the schema owner CINERENT.
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

-- FR-03: free copies of a movie in every store of the company
CREATE OR REPLACE VIEW v_availability AS
SELECT mc.company_id,
       mc.movie_id,
       mc.store_id,
       s.name AS store_name,
       mc.format_code,
       COUNT(*) AS total_copies,
       COUNT(CASE WHEN mc.status = 'AVAILABLE' THEN 1 END) AS available_copies
  FROM media_copy mc
  JOIN store s ON s.store_id = mc.store_id
 WHERE mc.status <> 'WITHDRAWN'
 GROUP BY mc.company_id, mc.movie_id, mc.store_id, s.name, mc.format_code;

-- derived attribute OUTSTANDING_BALANCE of CUSTOMER (ZBD section 5.4)
CREATE OR REPLACE VIEW v_customer_balance AS
SELECT c.customer_id,
       c.company_id,
       NVL(i.fees, 0) - NVL(p.paid_fees, 0)                      AS unpaid_fees,
       GREATEST(NVL(i.late_fees, 0) - NVL(p.paid_late_fees, 0), 0) AS unpaid_late_fees,
       NVL(i.fees, 0) + NVL(i.late_fees, 0) - NVL(p.paid_total, 0) AS outstanding_balance
  FROM customer c
  LEFT JOIN (SELECT r.customer_id,
                    SUM(ri.fee)      AS fees,
                    SUM(ri.late_fee) AS late_fees
               FROM rental r
               JOIN rental_item ri ON ri.rental_id = r.rental_id
              GROUP BY r.customer_id) i ON i.customer_id = c.customer_id
  LEFT JOIN (SELECT r.customer_id,
                    SUM(CASE WHEN p.payment_type = 'RENTAL_FEE' THEN p.amount END) AS paid_fees,
                    SUM(CASE WHEN p.payment_type = 'LATE_FEE' THEN p.amount END)   AS paid_late_fees,
                    SUM(p.amount) AS paid_total
               FROM payment p
               JOIN rental r ON r.rental_id = p.rental_id
              GROUP BY r.customer_id) p ON p.customer_id = c.customer_id;

-- customer as seen at the counter: age (derived), balance, open items, ready reservations.
-- Balance and open items come from the denormalised columns of CUSTOMER (ZBD 12.5);
-- V_CUSTOMER_BALANCE computes the same values from scratch and is used to check them.
CREATE OR REPLACE VIEW v_customer AS
SELECT c.customer_id,
       c.company_id,
       c.card_no,
       c.first_name,
       c.last_name,
       c.email,
       c.birth_date,
       TRUNC(MONTHS_BETWEEN(TRUNC(SYSDATE), c.birth_date) / 12) AS age,
       c.is_blocked,
       c.registered_on,
       GREATEST(c.unpaid_late_fees, 0) AS unpaid_late_fees,
       c.outstanding_balance,
       c.open_items,
       (SELECT COUNT(*)
          FROM reservation re
         WHERE re.customer_id = c.customer_id
           AND re.status = 'READY') AS ready_reservations,
       (SELECT MIN(cp.phone_number)
          FROM customer_phone cp
         WHERE cp.customer_id = c.customer_id) AS phone_number
  FROM customer c;

-- items of rentals with movie and customer data (receipt, return, history)
CREATE OR REPLACE VIEW v_rental_items AS
SELECT ri.rental_id,
       ri.company_id,
       r.customer_id,
       c.card_no,
       c.first_name,
       c.last_name,
       r.store_id,
       r.rented_at,
       ri.copy_id,
       mc.barcode,
       mc.status AS copy_status,
       m.movie_id,
       m.title,
       mc.format_code,
       ri.due_date,
       ri.returned_at,
       ri.fee,
       ri.late_fee_rate,
       ri.late_fee,
       ri.days_late
  FROM rental_item ri
  JOIN rental r      ON r.rental_id = ri.rental_id
  JOIN customer c    ON c.customer_id = r.customer_id
  JOIN media_copy mc ON mc.copy_id = ri.copy_id
  JOIN movie m       ON m.movie_id = mc.movie_id;

-- balance of every rental: what was charged and what was paid
CREATE OR REPLACE VIEW v_rental_balance AS
SELECT r.rental_id,
       r.company_id,
       r.customer_id,
       NVL(i.fees, 0)            AS fees,
       NVL(i.late_fees, 0)       AS late_fees,
       NVL(p.paid_fees, 0)       AS paid_fees,
       NVL(p.paid_late_fees, 0)  AS paid_late_fees,
       NVL(i.late_fees, 0) - NVL(p.paid_late_fees, 0) AS unpaid_late_fees
  FROM rental r
  LEFT JOIN (SELECT rental_id, SUM(fee) AS fees, SUM(late_fee) AS late_fees
               FROM rental_item GROUP BY rental_id) i ON i.rental_id = r.rental_id
  LEFT JOIN (SELECT rental_id,
                    SUM(CASE WHEN payment_type = 'RENTAL_FEE' THEN amount END) AS paid_fees,
                    SUM(CASE WHEN payment_type = 'LATE_FEE' THEN amount END)   AS paid_late_fees
               FROM payment GROUP BY rental_id) p ON p.rental_id = r.rental_id;

-- open items after the due date with the late fee accrued so far
CREATE OR REPLACE VIEW v_overdue AS
SELECT ri.rental_id,
       ri.company_id,
       r.store_id,
       c.customer_id,
       c.card_no,
       c.first_name,
       c.last_name,
       (SELECT MIN(cp.phone_number) FROM customer_phone cp
         WHERE cp.customer_id = c.customer_id) AS phone_number,
       mc.barcode,
       m.title,
       mc.format_code,
       ri.due_date,
       TRUNC(SYSDATE) - ri.due_date                     AS days_overdue,
       (TRUNC(SYSDATE) - ri.due_date) * ri.late_fee_rate AS late_fee_so_far
  FROM rental_item ri
  JOIN rental r      ON r.rental_id = ri.rental_id
  JOIN customer c    ON c.customer_id = r.customer_id
  JOIN media_copy mc ON mc.copy_id = ri.copy_id
  JOIN movie m       ON m.movie_id = mc.movie_id
 WHERE ri.returned_at IS NULL
   AND ri.due_date < TRUNC(SYSDATE);

-- reservations with movie and store names
CREATE OR REPLACE VIEW v_reservation AS
SELECT re.reservation_id,
       re.company_id,
       re.customer_id,
       re.movie_id,
       m.title,
       re.store_id,
       s.name AS store_name,
       re.format_code,
       re.copy_id,
       mc.barcode,
       re.status,
       re.reserved_at,
       re.notified_at,
       re.notified_at + INTERVAL '48' HOUR AS expires_at
  FROM reservation re
  JOIN movie m ON m.movie_id = re.movie_id
  JOIN store s ON s.store_id = re.store_id
  LEFT JOIN media_copy mc ON mc.copy_id = re.copy_id;

-- derived attribute VALID_TO of PRICE_LIST (ZBD section 5.4): the day before the next version
CREATE OR REPLACE VIEW v_price_list AS
SELECT pl.price_list_id,
       pl.company_id,
       pl.format_code,
       pl.is_new_release,
       pl.valid_from,
       LEAD(pl.valid_from) OVER (PARTITION BY pl.company_id, pl.format_code, pl.is_new_release
                                 ORDER BY pl.valid_from) - 1 AS valid_to,
       pl.daily_rate,
       pl.daily_late_fee,
       pl.rental_days
  FROM price_list pl;

-- derived attribute YEARS_OF_SERVICE of EMPLOYEE and the manager hierarchy (RB-14)
CREATE OR REPLACE VIEW v_employee AS
SELECT e.employee_id,
       e.company_id,
       e.store_id,
       s.name AS store_name,
       e.manager_id,
       e.first_name,
       e.last_name,
       e.role,
       e.hired_on,
       e.terminated_on,
       TRUNC(MONTHS_BETWEEN(NVL(e.terminated_on, TRUNC(SYSDATE)), e.hired_on) / 12) AS years_of_service
  FROM employee e
  JOIN store s ON s.store_id = e.store_id;

-- copies of the company with movie and store (inventory in the administration panel, FR-07)
CREATE OR REPLACE VIEW v_media_copy AS
SELECT mc.copy_id,
       mc.company_id,
       mc.barcode,
       mc.movie_id,
       m.title,
       mc.store_id,
       s.name AS store_name,
       mc.format_code,
       mc.status
  FROM media_copy mc
  JOIN movie m ON m.movie_id = mc.movie_id
  JOIN store s ON s.store_id = mc.store_id;

-- stores of the company (lists in the panels)
CREATE OR REPLACE VIEW v_store AS
SELECT store_id, company_id, name, street, postal_code, city
  FROM store;

-- FR-28: ranking of movies in the last 90 days
CREATE OR REPLACE VIEW v_top_movies AS
SELECT ri.company_id,
       m.movie_id,
       m.title,
       COUNT(*) AS rentals
  FROM rental_item ri
  JOIN rental r      ON r.rental_id = ri.rental_id
  JOIN media_copy mc ON mc.copy_id = ri.copy_id
  JOIN movie m       ON m.movie_id = mc.movie_id
 WHERE r.rented_at >= SYSTIMESTAMP - INTERVAL '90' DAY
 GROUP BY ri.company_id, m.movie_id, m.title;

-- FR-28: revenue by store and month
CREATE OR REPLACE VIEW v_revenue_by_store AS
SELECT p.company_id,
       r.store_id,
       s.name AS store_name,
       TRUNC(CAST(p.paid_at AS DATE), 'MM') AS month,
       SUM(CASE WHEN p.payment_type = 'RENTAL_FEE' THEN p.amount ELSE 0 END) AS rental_fees,
       SUM(CASE WHEN p.payment_type = 'LATE_FEE' THEN p.amount ELSE 0 END)   AS late_fees,
       SUM(p.amount) AS total
  FROM payment p
  JOIN rental r ON r.rental_id = p.rental_id
  JOIN store s  ON s.store_id = r.store_id
 GROUP BY p.company_id, r.store_id, s.name, TRUNC(CAST(p.paid_at AS DATE), 'MM');

-- e-mails waiting for the sender (monitoring)
CREATE OR REPLACE VIEW v_pending_notifications AS
SELECT notification_id, company_id, customer_id, kind, recipient, subject, created_at
  FROM notification_queue
 WHERE sent_at IS NULL;

GRANT SELECT ON v_availability     TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_media_copy       TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_customer         TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_customer_balance TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_rental_items     TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_rental_balance   TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_overdue          TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_reservation      TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_store            TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_price_list       TO role_clerk, role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_employee         TO role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_top_movies       TO role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_revenue_by_store TO role_manager, role_reports, role_app_admin;
GRANT SELECT ON v_pending_notifications TO role_app_admin;

BEGIN
  DBMS_OUTPUT.PUT_LINE('05_views: OK');
END;
/
