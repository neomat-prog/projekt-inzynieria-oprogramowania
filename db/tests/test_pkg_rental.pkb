-- =============================================================================
-- CineRent – tests/test_pkg_rental.pkb
-- =============================================================================
CREATE OR REPLACE PACKAGE BODY test_pkg_rental AS

  g_company   NUMBER;
  g_store1    NUMBER;
  g_store2    NUMBER;
  g_employee  NUMBER;
  g_adult     NUMBER;
  g_adult2    NUMBER;
  g_minor     NUMBER;
  g_movie     NUMBER;   -- standard, rated 12
  g_movie_18  NUMBER;   -- standard, rated 18
  g_movie_new NUMBER;   -- new release

  PROCEDURE ensure_format (p_code VARCHAR2, p_name VARCHAR2) IS
  BEGIN
    MERGE INTO media_format f
    USING (SELECT p_code AS format_code, p_name AS name FROM dual) s
       ON (f.format_code = s.format_code)
     WHEN NOT MATCHED THEN INSERT (format_code, name) VALUES (s.format_code, s.name);
  END;

  FUNCTION new_customer (p_card VARCHAR2, p_birth DATE) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO customer (company_id, card_no, first_name, last_name, email, birth_date)
    VALUES (g_company, p_card, 'Test', 'Klient', LOWER(p_card) || '@test.local', p_birth)
    RETURNING customer_id INTO v;
    RETURN v;
  END;

  FUNCTION new_movie (p_title VARCHAR2, p_rating VARCHAR2, p_new VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO movie (title, release_year, runtime_min, age_rating, is_new_release)
    VALUES (p_title, 2020, 100, p_rating, p_new)
    RETURNING movie_id INTO v;
    RETURN v;
  END;

  PROCEDURE new_copy (p_barcode VARCHAR2, p_movie NUMBER, p_store NUMBER DEFAULT NULL) IS
  BEGIN
    INSERT INTO media_copy (company_id, barcode, movie_id, store_id, format_code)
    VALUES (g_company, p_barcode, p_movie, NVL(p_store, g_store1), 'DVD');
  END;

  FUNCTION copy_status (p_barcode VARCHAR2) RETURN VARCHAR2 IS
    v VARCHAR2(10);
  BEGIN
    SELECT status INTO v FROM media_copy WHERE barcode = p_barcode;
    RETURN v;
  END;

  -- moves the open item of the copy back in time: rented p_days_ago, due p_due_offset
  PROCEDURE backdate (p_barcode VARCHAR2, p_days_ago NUMBER, p_due_offset NUMBER) IS
  BEGIN
    UPDATE rental r
       SET rented_at = SYSTIMESTAMP - NUMTODSINTERVAL(p_days_ago, 'DAY')
     WHERE rental_id = (SELECT ri.rental_id FROM rental_item ri
                          JOIN media_copy mc ON mc.copy_id = ri.copy_id
                         WHERE mc.barcode = p_barcode AND ri.returned_at IS NULL);
    UPDATE rental_item
       SET due_date = TRUNC(SYSDATE) + p_due_offset
     WHERE returned_at IS NULL
       AND copy_id = (SELECT copy_id FROM media_copy WHERE barcode = p_barcode);
  END;

  PROCEDURE setup_fixture IS
    v NUMBER;
  BEGIN
    ensure_format('DVD', 'DVD');
    ensure_format('BLU', 'Blu-ray');

    INSERT INTO company (tax_id, name, rental_limit, reservation_limit)
    VALUES ('9999999901', 'UT Company', 5, 3)
    RETURNING company_id INTO g_company;

    INSERT INTO store (company_id, name, street, postal_code, city)
    VALUES (g_company, 'UT Store 1', 'ul. Testowa 1', '00-001', 'Warszawa')
    RETURNING store_id INTO g_store1;
    INSERT INTO store (company_id, name, street, postal_code, city)
    VALUES (g_company, 'UT Store 2', 'ul. Testowa 2', '00-002', 'Warszawa')
    RETURNING store_id INTO g_store2;

    INSERT INTO employee (company_id, store_id, pesel, first_name, last_name, role, hired_on)
    VALUES (g_company, g_store1, '00000000001', 'Test', 'Pracownik', 'CLERK', DATE '2024-01-01')
    RETURNING employee_id INTO g_employee;

    g_adult  := new_customer('K9000001', DATE '1990-01-01');
    g_adult2 := new_customer('K9000002', DATE '1985-05-05');
    g_minor  := new_customer('K9000003', ADD_MONTHS(TRUNC(SYSDATE), -12 * 17));

    g_movie     := new_movie('UT Film standard', '12', 'N');
    g_movie_18  := new_movie('UT Film 18', '18', 'N');
    g_movie_new := new_movie('UT Film nowość', '12', 'Y');

    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (g_company, 'DVD', 'N', DATE '2026-01-01', 1.00, 2.00, 7);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (g_company, 'DVD', 'Y', DATE '2026-01-01', 3.00, 2.00, 2);

    FOR i IN 1 .. 7 LOOP
      new_copy('UT-STD-' || i, g_movie);
    END LOOP;
    new_copy('UT-NEW-1', g_movie_new);
    new_copy('UT-18-1', g_movie_18);
  END setup_fixture;

  PROCEDURE tc01_check_out_two_copies IS
    v_rental NUMBER;
    v_items  NUMBER;
    v_fee    NUMBER;
    v_due    DATE;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1,
                                     t_barcodes('UT-STD-1', 'UT-NEW-1'));

    SELECT COUNT(*), SUM(fee) INTO v_items, v_fee FROM rental_item WHERE rental_id = v_rental;
    ut.expect(v_items).to_equal(2);
    ut.expect(v_fee).to_equal(7 + 6);    -- 7 days x 1.00 + 2 days x 3.00

    SELECT ri.due_date INTO v_due FROM rental_item ri
      JOIN media_copy mc ON mc.copy_id = ri.copy_id WHERE mc.barcode = 'UT-NEW-1';
    ut.expect(v_due).to_equal(TRUNC(SYSDATE) + 2);   -- RB-04

    ut.expect(copy_status('UT-STD-1')).to_equal('RENTED');
    ut.expect(copy_status('UT-NEW-1')).to_equal('RENTED');
  END tc01_check_out_two_copies;

  PROCEDURE tc02_limit_exceeded IS
    v_rental NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1,
                  t_barcodes('UT-STD-1', 'UT-STD-2', 'UT-STD-3', 'UT-STD-4', 'UT-STD-5'));
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-6'));
  END tc02_limit_exceeded;

  PROCEDURE tc03_unpaid_late_fee IS
    v_rental NUMBER;
    v_fee    NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-1'));
    backdate('UT-STD-1', 10, -3);
    v_fee := pkg_rental.check_in('UT-STD-1', g_store1);
    ut.expect(v_fee).to_equal(6);
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-2'));
  END tc03_unpaid_late_fee;

  PROCEDURE tc05_late_return_other_store IS
    v_rental NUMBER;
    v_fee    NUMBER;
    v_store  NUMBER;
    v_hist   NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-1'));
    backdate('UT-STD-1', 10, -3);

    v_fee := pkg_rental.check_in('UT-STD-1', g_store2);

    ut.expect(v_fee).to_equal(3 * 2.00);
    ut.expect(copy_status('UT-STD-1')).to_equal('AVAILABLE');
    SELECT store_id INTO v_store FROM media_copy WHERE barcode = 'UT-STD-1';
    ut.expect(v_store).to_equal(g_store2);
    SELECT COUNT(*) INTO v_hist FROM media_copy_store_hist h
      JOIN media_copy mc ON mc.copy_id = h.copy_id
     WHERE mc.barcode = 'UT-STD-1' AND h.store_id = g_store2;
    ut.expect(v_hist).to_equal(1);
  END tc05_late_return_other_store;

  PROCEDURE tc07_return_on_due_date IS
    v_rental NUMBER;
    v_fee    NUMBER;
  BEGIN
    -- due today: no late fee whatever the hour of the return
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-1'));
    backdate('UT-STD-1', 7, 0);
    v_fee := pkg_rental.check_in('UT-STD-1', g_store1);
    ut.expect(v_fee).to_equal(0);

    -- due yesterday: one started day
    v_rental := pkg_rental.check_out(g_adult2, g_employee, g_store1, t_barcodes('UT-STD-2'));
    backdate('UT-STD-2', 8, -1);
    v_fee := pkg_rental.check_in('UT-STD-2', g_store1);
    ut.expect(v_fee).to_equal(2.00);
  END tc07_return_on_due_date;

  PROCEDURE tc08_limit_in_one_call IS
    v_rental NUMBER;
    v_items  NUMBER;
  BEGIN
    UPDATE company SET rental_limit = 2 WHERE company_id = g_company;
    BEGIN
      v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1,
                                       t_barcodes('UT-STD-1', 'UT-STD-2', 'UT-STD-3'));
      ut.fail('Expected ORA-20011');
    EXCEPTION
      WHEN OTHERS THEN
        ut.expect(SQLCODE).to_equal(-20011);
    END;
    SELECT COUNT(*) INTO v_items FROM rental r JOIN rental_item ri ON ri.rental_id = r.rental_id
     WHERE r.customer_id = g_adult;
    ut.expect(v_items).to_equal(0);
    ut.expect(copy_status('UT-STD-1')).to_equal('AVAILABLE');
  END tc08_limit_in_one_call;

  PROCEDURE rb09_age_rating IS
    v_rental NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_minor, g_employee, g_store1, t_barcodes('UT-18-1'));
  END rb09_age_rating;

  PROCEDURE uc02_reserved_for_other IS
    v_res    NUMBER;
    v_rental NUMBER;
  BEGIN
    UPDATE media_copy SET status = 'RENTED' WHERE barcode LIKE 'UT-STD-%' AND barcode <> 'UT-STD-1';
    v_res := pkg_reservation.reserve(g_adult, g_movie, g_store1);         -- gets UT-STD-1
    ut.expect(copy_status('UT-STD-1')).to_equal('RESERVED');
    v_rental := pkg_rental.check_out(g_adult2, g_employee, g_store1, t_barcodes('UT-STD-1'));
  END uc02_reserved_for_other;

  PROCEDURE uc02_reservation_fulfilled IS
    v_res    NUMBER;
    v_rental NUMBER;
    v_status VARCHAR2(12);
  BEGIN
    UPDATE media_copy SET status = 'RENTED' WHERE barcode LIKE 'UT-STD-%' AND barcode <> 'UT-STD-1';
    v_res := pkg_reservation.reserve(g_adult, g_movie, g_store1);
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-1'));
    SELECT status INTO v_status FROM reservation WHERE reservation_id = v_res;
    ut.expect(v_status).to_equal('FULFILLED');
    ut.expect(copy_status('UT-STD-1')).to_equal('RENTED');
  END uc02_reservation_fulfilled;

  PROCEDURE fr18_return_assigns_reservation IS
    v_rental NUMBER;
    v_res    NUMBER;
    v_fee    NUMBER;
    v_status VARCHAR2(12);
    v_queued NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-18-1'));
    v_res := pkg_reservation.reserve(g_adult2, g_movie_18, g_store1);
    SELECT status INTO v_status FROM reservation WHERE reservation_id = v_res;
    ut.expect(v_status).to_equal('PENDING');

    v_fee := pkg_rental.check_in('UT-18-1', g_store1);

    SELECT status INTO v_status FROM reservation WHERE reservation_id = v_res;
    ut.expect(v_status).to_equal('READY');
    ut.expect(copy_status('UT-18-1')).to_equal('RESERVED');
    SELECT COUNT(*) INTO v_queued FROM notification_queue
     WHERE customer_id = g_adult2 AND kind = 'RESERVATION_READY';
    ut.expect(v_queued).to_equal(1);
  END fr18_return_assigns_reservation;

  PROCEDURE rb02_status_history IS
    v_rental NUMBER;
    v_fee    NUMBER;
    v_count  NUMBER;
  BEGIN
    v_rental := pkg_rental.check_out(g_adult, g_employee, g_store1, t_barcodes('UT-STD-1'));
    v_fee := pkg_rental.check_in('UT-STD-1', g_store1, p_damaged => TRUE);
    SELECT COUNT(*) INTO v_count FROM media_copy_status_hist h
      JOIN media_copy mc ON mc.copy_id = h.copy_id
     WHERE mc.barcode = 'UT-STD-1';
    ut.expect(v_count).to_equal(3);   -- AVAILABLE, RENTED, DAMAGED
    ut.expect(copy_status('UT-STD-1')).to_equal('DAMAGED');
  END rb02_status_history;

  PROCEDURE rb12_consent_immutable IS
  BEGIN
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (g_adult, 'MARKETING', SYSTIMESTAMP, g_company, 'Y', 'STORE');
    UPDATE customer_consent SET is_granted = 'N' WHERE customer_id = g_adult;
  END rb12_consent_immutable;

  PROCEDURE rb13_genre_cycle IS
    v_a NUMBER;
    v_b NUMBER;
  BEGIN
    INSERT INTO genre (name) VALUES ('UT gatunek A') RETURNING genre_id INTO v_a;
    INSERT INTO genre (name, parent_genre_id) VALUES ('UT gatunek B', v_a) RETURNING genre_id INTO v_b;
    UPDATE genre SET parent_genre_id = v_b WHERE genre_id = v_a;
  END rb13_genre_cycle;

END test_pkg_rental;
/
