-- =============================================================================
-- CineRent – 08_fixes_iteration1.sql
-- Fix of BUG-04 (IP report, listing 5): a return on the due date was charged
-- a late fee for one day. Days late are now counted from the return date
-- truncated to the day; the due date never has a time part.
-- Run as the schema owner CINERENT.
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

ALTER TABLE rental_item
  ADD CONSTRAINT rental_item_due_date_ck CHECK (due_date = TRUNC(due_date));

ALTER TABLE rental_item DROP COLUMN days_late;

ALTER TABLE rental_item ADD (
  days_late NUMBER(4) GENERATED ALWAYS AS (
    CASE WHEN returned_at IS NULL THEN NULL
         ELSE GREATEST(TRUNC(CAST(returned_at AS DATE)) - due_date, 0)
    END) VIRTUAL);

COMMENT ON COLUMN rental_item.days_late IS 'Derived: started days after the due date (RB-05, fixed BUG-04)';

-- objects depending on the column are recompiled
BEGIN
  DBMS_UTILITY.COMPILE_SCHEMA(schema => USER, compile_all => FALSE);
  DBMS_OUTPUT.PUT_LINE('08_fixes_iteration1: OK');
END;
/
