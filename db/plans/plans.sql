-- =============================================================================
-- CineRent – db/plans/plans.sql
-- ZBD report 2, section 9: execution plans before and after physical design.
-- Works on experiment tables X_* filled with generated data, so the production
-- schema stays exactly as it is. Run as the schema owner CINERENT:
--   sqlplus -s -L cinerent/<password>@//localhost:1521/FREEPDB1 @db/plans/plans.sql
-- Every plan is printed with DBMS_XPLAN; the output goes to the ZBD report.
-- =============================================================================
SET LINESIZE 200
SET PAGESIZE 500
SET FEEDBACK OFF
SET VERIFY OFF
SET TRIMOUT ON
SET TAB OFF
SET SERVEROUTPUT ON
COLUMN plan_table_output FORMAT A200

PROMPT ===== cleanup of earlier runs
BEGIN
  FOR c IN (SELECT cluster_name FROM user_clusters WHERE cluster_name LIKE 'X\_%' ESCAPE '\') LOOP
    EXECUTE IMMEDIATE 'DROP CLUSTER ' || c.cluster_name || ' INCLUDING TABLES CASCADE CONSTRAINTS';
  END LOOP;
  FOR t IN (SELECT table_name FROM user_tables WHERE table_name LIKE 'X\_%' ESCAPE '\') LOOP
    EXECUTE IMMEDIATE 'DROP TABLE ' || t.table_name || ' CASCADE CONSTRAINTS PURGE';
  END LOOP;
END;
/

WHENEVER SQLERROR EXIT FAILURE

PROMPT ===== generated data (sizes as in the operational requirements, ZBD 6.1)
CREATE TABLE x_customer AS
SELECT LEVEL AS customer_id,
       MOD(LEVEL, 20) + 1 AS company_id,
       'K' || TO_CHAR(100000 + LEVEL) AS card_no,
       CASE WHEN MOD(LEVEL, 500) = 0 THEN 'Nowak'
            ELSE INITCAP(DBMS_RANDOM.STRING('L', 9)) END AS last_name,
       INITCAP(DBMS_RANDOM.STRING('L', 6)) AS first_name
  FROM dual CONNECT BY LEVEL <= 100000;
ALTER TABLE x_customer ADD CONSTRAINT x_customer_pk PRIMARY KEY (customer_id);

CREATE TABLE x_media_copy AS
SELECT LEVEL AS copy_id,
       MOD(LEVEL, 20) + 1 AS company_id,
       MOD(LEVEL, 5000) + 1 AS movie_id,
       MOD(LEVEL, 60) + 1 AS store_id,
       CASE MOD(LEVEL, 3) WHEN 0 THEN 'DVD' WHEN 1 THEN 'BLU' ELSE 'UHD' END AS format_code,
       CASE WHEN MOD(LEVEL, 100) < 70 THEN 'AVAILABLE'
            WHEN MOD(LEVEL, 100) < 90 THEN 'RENTED'
            WHEN MOD(LEVEL, 100) < 95 THEN 'RESERVED'
            WHEN MOD(LEVEL, 100) < 97 THEN 'DAMAGED'
            WHEN MOD(LEVEL, 100) < 98 THEN 'IN_REPAIR'
            ELSE 'WITHDRAWN' END AS status
  FROM dual CONNECT BY LEVEL <= 60000;
ALTER TABLE x_media_copy ADD CONSTRAINT x_media_copy_pk PRIMARY KEY (copy_id);

CREATE TABLE x_rental AS
SELECT LEVEL AS rental_id,
       MOD(LEVEL, 20) + 1 AS company_id,
       TRUNC(DBMS_RANDOM.VALUE(1, 100001)) AS customer_id,
       MOD(LEVEL, 60) + 1 AS store_id,
       SYSTIMESTAMP - NUMTODSINTERVAL(DBMS_RANDOM.VALUE(0, 730), 'DAY') AS rented_at
  FROM dual CONNECT BY LEVEL <= 300000;
ALTER TABLE x_rental ADD CONSTRAINT x_rental_pk PRIMARY KEY (rental_id);

CREATE TABLE x_rental_item AS
SELECT r.rental_id,
       r.company_id,
       MOD(r.rental_id * 7 + n.k, 60000) + 1 AS copy_id,
       TRUNC(CAST(r.rented_at AS DATE)) + 7 AS due_date,
       CASE WHEN r.rented_at < SYSTIMESTAMP - INTERVAL '14' DAY OR DBMS_RANDOM.VALUE < 0.8
            THEN CAST(r.rented_at AS DATE) + DBMS_RANDOM.VALUE(1, 9) END AS returned_at,
       ROUND(DBMS_RANDOM.VALUE(3, 15), 2) AS fee
  FROM x_rental r
  CROSS JOIN (SELECT 1 AS k FROM dual UNION ALL SELECT 2 FROM dual) n
 WHERE n.k = 1 OR MOD(r.rental_id, 2) = 0;
ALTER TABLE x_rental_item ADD CONSTRAINT x_rental_item_pk PRIMARY KEY (rental_id, copy_id);

CREATE TABLE x_payment AS
SELECT LEVEL AS payment_id,
       LEVEL AS rental_id,
       ROUND(DBMS_RANDOM.VALUE(3, 40), 2) AS amount,
       SYSTIMESTAMP - NUMTODSINTERVAL(DBMS_RANDOM.VALUE(0, 730), 'DAY') AS paid_at
  FROM dual CONNECT BY LEVEL <= 300000;

CREATE TABLE x_movie AS
SELECT LEVEL AS movie_id,
       CASE WHEN MOD(LEVEL, 5000) = 0 THEN 'Incepcja ' || TO_CHAR(LEVEL / 5000)
            ELSE INITCAP(DBMS_RANDOM.STRING('L', 7)) || ' ' || INITCAP(DBMS_RANDOM.STRING('L', 9)) END AS title
  FROM dual CONNECT BY LEVEL <= 50000;
ALTER TABLE x_movie ADD CONSTRAINT x_movie_pk PRIMARY KEY (movie_id);

-- consents: heap table with a primary key index and the same data as an IOT
CREATE TABLE x_consent_heap AS
SELECT c.customer_id,
       t.consent_type,
       SYSTIMESTAMP - NUMTODSINTERVAL(v.n * 100, 'DAY') AS valid_from,
       CASE WHEN MOD(c.customer_id + v.n, 2) = 0 THEN 'Y' ELSE 'N' END AS is_granted
  FROM (SELECT LEVEL AS customer_id FROM dual CONNECT BY LEVEL <= 50000) c
  CROSS JOIN (SELECT 'TERMS' AS consent_type FROM dual UNION ALL SELECT 'PRIVACY' FROM dual
              UNION ALL SELECT 'MARKETING' FROM dual) t
  CROSS JOIN (SELECT 1 AS n FROM dual UNION ALL SELECT 2 FROM dual) v;
ALTER TABLE x_consent_heap ADD CONSTRAINT x_consent_heap_pk PRIMARY KEY (customer_id, consent_type, valid_from);

CREATE TABLE x_consent_iot (
  customer_id   NUMBER,
  consent_type  VARCHAR2(12),
  valid_from    TIMESTAMP,
  is_granted    CHAR(1),
  CONSTRAINT x_consent_iot_pk PRIMARY KEY (customer_id, consent_type, valid_from)
) ORGANIZATION INDEX;
INSERT INTO x_consent_iot SELECT * FROM x_consent_heap;
COMMIT;

-- index cluster: a rental and its items stored in the same blocks
CREATE CLUSTER x_rental_cl (rental_id NUMBER) SIZE 256;
CREATE INDEX x_rental_cl_ix ON CLUSTER x_rental_cl;
CREATE TABLE x_rental_c CLUSTER x_rental_cl (rental_id) AS SELECT * FROM x_rental;
CREATE TABLE x_rental_item_c CLUSTER x_rental_cl (rental_id) AS SELECT * FROM x_rental_item;

BEGIN
  FOR t IN (SELECT table_name FROM user_tables WHERE table_name LIKE 'X\_%' ESCAPE '\') LOOP
    DBMS_STATS.GATHER_TABLE_STATS(USER, t.table_name, cascade => TRUE);
  END LOOP;
END;
/
SELECT table_name, num_rows, blocks FROM user_tables WHERE table_name LIKE 'X\_%' ESCAPE '\' ORDER BY table_name;

WHENEVER SQLERROR CONTINUE
DELETE FROM plan_table WHERE statement_id LIKE 'E%';

PROMPT
PROMPT ===== E1 B*-tree index (normal, composite): overdue items of one company
EXPLAIN PLAN SET STATEMENT_ID = 'E1_BEFORE' FOR
SELECT rental_id, copy_id, due_date FROM x_rental_item
 WHERE company_id = 7 AND returned_at IS NULL AND due_date < TRUNC(SYSDATE);
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E1_BEFORE', 'TYPICAL'));
CREATE INDEX x_rental_item_due_ix ON x_rental_item (company_id, due_date, returned_at);
EXEC DBMS_STATS.GATHER_INDEX_STATS(USER, 'X_RENTAL_ITEM_DUE_IX');
EXPLAIN PLAN SET STATEMENT_ID = 'E1_AFTER' FOR
SELECT rental_id, copy_id, due_date FROM x_rental_item
 WHERE company_id = 7 AND returned_at IS NULL AND due_date < TRUNC(SYSDATE);
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E1_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E2 function-based index: customer by last name, case-insensitive
CREATE INDEX x_customer_name_ix ON x_customer (company_id, last_name);
EXPLAIN PLAN SET STATEMENT_ID = 'E2_BEFORE' FOR
SELECT customer_id, card_no, first_name, last_name FROM x_customer
 WHERE company_id = 1 AND UPPER(last_name) LIKE 'NOWAK%';
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E2_BEFORE', 'TYPICAL'));
CREATE INDEX x_customer_uname_ix ON x_customer (company_id, UPPER(last_name));
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'X_CUSTOMER', cascade => TRUE);
EXPLAIN PLAN SET STATEMENT_ID = 'E2_AFTER' FOR
SELECT customer_id, card_no, first_name, last_name FROM x_customer
 WHERE company_id = 1 AND UPPER(last_name) LIKE 'NOWAK%';
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E2_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E3 index-organized table (IOT): latest marketing consent of a customer
EXPLAIN PLAN SET STATEMENT_ID = 'E3_BEFORE' FOR
SELECT is_granted FROM x_consent_heap
 WHERE customer_id = 4242 AND consent_type = 'MARKETING'
 ORDER BY valid_from DESC FETCH FIRST 1 ROW ONLY;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E3_BEFORE', 'TYPICAL'));
EXPLAIN PLAN SET STATEMENT_ID = 'E3_AFTER' FOR
SELECT is_granted FROM x_consent_iot
 WHERE customer_id = 4242 AND consent_type = 'MARKETING'
 ORDER BY valid_from DESC FETCH FIRST 1 ROW ONLY;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E3_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E4 bitmap indexes: damaged UHD copies (report, low-cardinality columns)
EXPLAIN PLAN SET STATEMENT_ID = 'E4_BEFORE' FOR
SELECT COUNT(*) FROM x_media_copy
 WHERE status IN ('DAMAGED', 'IN_REPAIR') AND format_code = 'UHD';
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E4_BEFORE', 'TYPICAL'));
CREATE BITMAP INDEX x_media_copy_status_bix ON x_media_copy (status);
CREATE BITMAP INDEX x_media_copy_format_bix ON x_media_copy (format_code);
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'X_MEDIA_COPY', cascade => TRUE);
EXPLAIN PLAN SET STATEMENT_ID = 'E4_AFTER' FOR
SELECT COUNT(*) FROM x_media_copy
 WHERE status IN ('DAMAGED', 'IN_REPAIR') AND format_code = 'UHD';
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E4_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E5 index cluster: a rental with its items (heap tables vs cluster)
EXPLAIN PLAN SET STATEMENT_ID = 'E5_BEFORE' FOR
SELECT r.rental_id, r.rented_at, i.copy_id, i.fee
  FROM x_rental r JOIN x_rental_item i ON i.rental_id = r.rental_id
 WHERE r.rental_id = 123456;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E5_BEFORE', 'TYPICAL'));
EXPLAIN PLAN SET STATEMENT_ID = 'E5_AFTER' FOR
SELECT r.rental_id, r.rented_at, i.copy_id, i.fee
  FROM x_rental_c r JOIN x_rental_item_c i ON i.rental_id = r.rental_id
 WHERE r.rental_id = 123456;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E5_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E6 key compression: the same index before and after REBUILD COMPRESS 1
CREATE INDEX x_rental_store_ix ON x_rental (store_id, rented_at);
EXEC DBMS_STATS.GATHER_INDEX_STATS(USER, 'X_RENTAL_STORE_IX');
SELECT 'before' AS stage, index_name, compression, leaf_blocks, blevel
  FROM user_indexes WHERE index_name = 'X_RENTAL_STORE_IX';
ALTER INDEX x_rental_store_ix REBUILD COMPRESS 1;
EXEC DBMS_STATS.GATHER_INDEX_STATS(USER, 'X_RENTAL_STORE_IX');
SELECT 'after' AS stage, index_name, compression, leaf_blocks, blevel
  FROM user_indexes WHERE index_name = 'X_RENTAL_STORE_IX';
EXPLAIN PLAN SET STATEMENT_ID = 'E6_AFTER' FOR
SELECT COUNT(*) FROM x_rental
 WHERE store_id = 12 AND rented_at >= SYSTIMESTAMP - INTERVAL '30' DAY;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E6_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E7 reverse key index: equality works, a range does not
CREATE INDEX x_payment_id_rix ON x_payment (payment_id) REVERSE;
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'X_PAYMENT', cascade => TRUE);
EXPLAIN PLAN SET STATEMENT_ID = 'E7_EQUAL' FOR
SELECT amount FROM x_payment WHERE payment_id = 150000;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E7_EQUAL', 'TYPICAL'));
EXPLAIN PLAN SET STATEMENT_ID = 'E7_RANGE' FOR
SELECT SUM(amount) FROM x_payment WHERE payment_id BETWEEN 150000 AND 150100;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E7_RANGE', 'TYPICAL'));

PROMPT
PROMPT ===== E8 ascending and descending key: newest rentals per store of a company
EXPLAIN PLAN SET STATEMENT_ID = 'E8_BEFORE' FOR
SELECT rental_id, store_id, rented_at FROM x_rental
 WHERE company_id = 7 ORDER BY store_id ASC, rented_at DESC FETCH FIRST 20 ROWS ONLY;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E8_BEFORE', 'TYPICAL'));
CREATE INDEX x_rental_company_desc_ix ON x_rental (company_id, store_id ASC, rented_at DESC, rental_id);
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'X_RENTAL', cascade => TRUE);
EXPLAIN PLAN SET STATEMENT_ID = 'E8_AFTER' FOR
SELECT rental_id, store_id, rented_at FROM x_rental
 WHERE company_id = 7 ORDER BY store_id ASC, rented_at DESC FETCH FIRST 20 ROWS ONLY;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E8_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== E9 domain index (Oracle Text): catalogue search by a word of the title
EXPLAIN PLAN SET STATEMENT_ID = 'E9_BEFORE' FOR
SELECT movie_id, title FROM x_movie WHERE UPPER(title) LIKE '%INCEPCJA%';
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E9_BEFORE', 'TYPICAL'));
CREATE INDEX x_movie_title_ctx ON x_movie (title) INDEXTYPE IS CTXSYS.CONTEXT;
EXEC DBMS_STATS.GATHER_TABLE_STATS(USER, 'X_MOVIE', cascade => TRUE);
EXPLAIN PLAN SET STATEMENT_ID = 'E9_AFTER' FOR
SELECT movie_id, title FROM x_movie WHERE CONTAINS(title, 'incepcja') > 0;
SELECT plan_table_output FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE', 'E9_AFTER', 'TYPICAL'));

PROMPT
PROMPT ===== sizes of the experiment indexes
SELECT index_name, index_type, compression, leaf_blocks
  FROM user_indexes WHERE table_name LIKE 'X\_%' ESCAPE '\' ORDER BY table_name, index_name;

PROMPT ===== done
EXIT
