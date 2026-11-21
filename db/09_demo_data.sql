-- =============================================================================
-- CineRent – 09_demo_data.sql
-- Demo data for the pilot (IP report, section 4.1) and for the test scenarios
-- TC-01 … TC-08. Two companies show the isolation of data (RB-11, TC-06).
-- All demo accounts have the password: Cinerent2026!
-- Run as the schema owner CINERENT (VPD does not limit the owner).
-- =============================================================================
WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON

DECLARE
  c_hash CONSTANT VARCHAR2(100) := '$2b$10$CjLlhLpVJkhbHYM0VgUsv.kOLfT4hpcLqQW5iLEhBx17dfsrIg6Bq';

  v_kadr      NUMBER;  v_film       NUMBER;
  v_centrum   NUMBER;  v_ligota     NUMBER;  v_chorzow NUMBER;  v_gliwice NUMBER;
  v_admin     NUMBER;  v_mgr1       NUMBER;  v_mgr2    NUMBER;  v_mgr3    NUMBER;
  v_clerk1    NUMBER;  v_clerk2     NUMBER;  v_clerk3  NUMBER;
  v_f_admin   NUMBER;  v_f_clerk    NUMBER;
  v_anna      NUMBER;  v_piotr      NUMBER;  v_ewa     NUMBER;  v_tomasz  NUMBER;
  v_jan       NUMBER;
  v_id        NUMBER;
  v_rental    NUMBER;
  v_copy      NUMBER;
  v_price     NUMBER;

  TYPE t_ids IS TABLE OF NUMBER INDEX BY VARCHAR2(40);
  m t_ids;   -- movies by short key
  g t_ids;   -- genres
  p t_ids;   -- persons

  FUNCTION add_genre (p_name VARCHAR2, p_parent NUMBER DEFAULT NULL) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO genre (name, parent_genre_id) VALUES (p_name, p_parent) RETURNING genre_id INTO v;
    RETURN v;
  END;

  FUNCTION add_movie (p_title VARCHAR2, p_original VARCHAR2, p_year NUMBER, p_min NUMBER,
                      p_rating VARCHAR2, p_new VARCHAR2, p_desc VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO movie (title, original_title, release_year, runtime_min, age_rating,
                       is_new_release, description)
    VALUES (p_title, p_original, p_year, p_min, p_rating, p_new, p_desc)
    RETURNING movie_id INTO v;
    RETURN v;
  END;

  FUNCTION add_person (p_first VARCHAR2, p_last VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO person (first_name, last_name) VALUES (p_first, p_last) RETURNING person_id INTO v;
    RETURN v;
  END;

  PROCEDURE credit (p_movie NUMBER, p_person NUMBER, p_role VARCHAR2, p_character VARCHAR2 DEFAULT NULL) IS
  BEGIN
    INSERT INTO movie_person (movie_id, person_id, role, character_name)
    VALUES (p_movie, p_person, p_role, p_character);
  END;

  PROCEDURE classify (p_movie NUMBER, p_genre NUMBER) IS
  BEGIN
    INSERT INTO movie_genre (movie_id, genre_id) VALUES (p_movie, p_genre);
  END;

  FUNCTION add_store (p_company NUMBER, p_name VARCHAR2, p_street VARCHAR2,
                      p_postal VARCHAR2, p_city VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO store (company_id, name, street, postal_code, city)
    VALUES (p_company, p_name, p_street, p_postal, p_city)
    RETURNING store_id INTO v;
    RETURN v;
  END;

  FUNCTION add_employee (p_company NUMBER, p_store NUMBER, p_manager NUMBER, p_pesel VARCHAR2,
                         p_first VARCHAR2, p_last VARCHAR2, p_role VARCHAR2, p_login VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO employee (company_id, store_id, manager_id, pesel, first_name, last_name, role, hired_on)
    VALUES (p_company, p_store, p_manager, p_pesel, p_first, p_last, p_role, DATE '2024-03-01')
    RETURNING employee_id INTO v;
    v_id := pkg_account.create_account(p_login, c_hash, 'EMPLOYEE', p_employee_id => v,
                                       p_company_id => p_company, p_confirmed => 'Y');
    RETURN v;
  END;

  FUNCTION add_customer (p_company NUMBER, p_card VARCHAR2, p_first VARCHAR2, p_last VARCHAR2,
                         p_email VARCHAR2, p_birth DATE, p_street VARCHAR2, p_postal VARCHAR2,
                         p_city VARCHAR2, p_phone VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO customer (company_id, card_no, first_name, last_name, email, birth_date,
                          street, postal_code, city, registered_on)
    VALUES (p_company, p_card, p_first, p_last, p_email, p_birth, p_street, p_postal, p_city,
            DATE '2026-01-15')
    RETURNING customer_id INTO v;
    IF p_phone IS NOT NULL THEN
      INSERT INTO customer_phone (customer_id, phone_number, company_id, phone_type)
      VALUES (v, p_phone, p_company, 'MOBILE');
    END IF;
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v, 'TERMS', TIMESTAMP '2026-01-15 12:00:00', p_company, 'Y', 'STORE');
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v, 'PRIVACY', TIMESTAMP '2026-01-15 12:00:00', p_company, 'Y', 'STORE');
    INSERT INTO customer_consent (customer_id, consent_type, valid_from, company_id, is_granted, source)
    VALUES (v, 'MARKETING', TIMESTAMP '2026-01-15 12:00:00', p_company, 'N', 'STORE');
    RETURN v;
  END;

  FUNCTION add_copy (p_company NUMBER, p_barcode VARCHAR2, p_movie NUMBER, p_store NUMBER,
                     p_format VARCHAR2, p_price NUMBER) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    INSERT INTO media_copy (company_id, barcode, movie_id, store_id, format_code,
                            condition, purchased_on, purchase_price)
    VALUES (p_company, p_barcode, p_movie, p_store, p_format, 'GOOD', DATE '2026-02-01', p_price)
    RETURNING copy_id INTO v;
    RETURN v;
  END;

  PROCEDURE add_prices (p_company NUMBER) IS
  BEGIN
    -- pilot price list (IP report, table "Usługi wypożyczalni i przykładowy cennik")
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'DVD', 'Y', DATE '2026-01-01', 3.00, 2.00, 2);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'BLU', 'Y', DATE '2026-01-01', 4.00, 3.00, 2);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'UHD', 'Y', DATE '2026-01-01', 5.00, 4.00, 2);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'DVD', 'N', DATE '2026-01-01', 1.00, 2.00, 7);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'BLU', 'N', DATE '2026-01-01', 1.50, 3.00, 7);
    INSERT INTO price_list (company_id, format_code, is_new_release, valid_from, daily_rate, daily_late_fee, rental_days)
    VALUES (p_company, 'UHD', 'N', DATE '2026-01-01', 2.00, 4.00, 7);
  END;

  FUNCTION price_for (p_company NUMBER, p_format VARCHAR2, p_new VARCHAR2) RETURN NUMBER IS
    v NUMBER;
  BEGIN
    SELECT price_list_id INTO v FROM price_list
     WHERE company_id = p_company AND format_code = p_format AND is_new_release = p_new;
    RETURN v;
  END;
BEGIN
  -- ---------------------------------------------------------------- dictionaries
  INSERT INTO media_format (format_code, name) VALUES ('DVD', 'DVD');
  INSERT INTO media_format (format_code, name) VALUES ('BLU', 'Blu-ray');
  INSERT INTO media_format (format_code, name) VALUES ('UHD', '4K UHD Blu-ray');

  g('drama')    := add_genre('Dramat');
  g('comedy')   := add_genre('Komedia');
  g('action')   := add_genre('Akcja');
  g('thriller') := add_genre('Thriller');
  g('scifi')    := add_genre('Science fiction');
  g('anim')     := add_genre('Animacja');
  g('history')  := add_genre('Historyczny');
  g('psycho')   := add_genre('Thriller psychologiczny', g('thriller'));
  g('family')   := add_genre('Animacja familijna', g('anim'));

  -- ---------------------------------------------------------------- catalogue
  m('inception') := add_movie('Incepcja', 'Inception', 2010, 148, '12', 'N',
    'Złodziej wykradający sekrety ze snów dostaje zadanie odwrotne: zaszczepić myśl w umyśle ofiary.');
  m('matrix')    := add_movie('Matrix', 'The Matrix', 1999, 136, '16', 'N',
    'Haker Neo odkrywa, że świat, który zna, jest symulacją.');
  m('shrek')     := add_movie('Shrek', 'Shrek', 2001, 90, '0', 'N',
    'Ogr Shrek wyrusza na wyprawę, by odzyskać spokój na swoim bagnie.');
  m('joker')     := add_movie('Joker', 'Joker', 2019, 122, '18', 'N',
    'Historia Arthura Flecka, komika, którego życie wymyka się spod kontroli.');
  m('dune2')     := add_movie('Diuna: Część druga', 'Dune: Part Two', 2024, 166, '12', 'Y',
    'Paul Atryda jednoczy się z Fremenami przeciwko spiskowcom, którzy zniszczyli jego rodzinę.');
  m('oppen')     := add_movie('Oppenheimer', 'Oppenheimer', 2023, 180, '16', 'Y',
    'Historia J. Roberta Oppenheimera i projektu Manhattan.');
  m('corpus')    := add_movie('Boże Ciało', NULL, 2019, 115, '16', 'N',
    'Wychowanek poprawczaka udaje księdza w małej parafii.');
  m('interst')   := add_movie('Interstellar', 'Interstellar', 2014, 169, '12', 'N',
    'Grupa badaczy wyrusza przez tunel czasoprzestrzenny w poszukiwaniu nowego domu dla ludzkości.');
  m('gladiator') := add_movie('Gladiator', 'Gladiator', 2000, 155, '16', 'N',
    'Zdradzony rzymski generał wraca jako gladiator, by pomścić rodzinę.');
  m('toystory')  := add_movie('Toy Story', 'Toy Story', 1995, 81, '0', 'N',
    'Kowboj Chudy i astronauta Buzz Astral rywalizują o względy chłopca.');

  classify(m('inception'), g('scifi'));   classify(m('inception'), g('action'));
  classify(m('matrix'), g('scifi'));      classify(m('matrix'), g('action'));
  classify(m('shrek'), g('family'));      classify(m('shrek'), g('comedy'));
  classify(m('joker'), g('psycho'));      classify(m('joker'), g('drama'));
  classify(m('dune2'), g('scifi'));
  classify(m('oppen'), g('history'));     classify(m('oppen'), g('drama'));
  classify(m('corpus'), g('drama'));
  classify(m('interst'), g('scifi'));     classify(m('interst'), g('drama'));
  classify(m('gladiator'), g('history')); classify(m('gladiator'), g('action'));
  classify(m('toystory'), g('family'));

  p('nolan')    := add_person('Christopher', 'Nolan');
  p('dicaprio') := add_person('Leonardo', 'DiCaprio');
  p('wachowski'):= add_person('Lana', 'Wachowski');
  p('reeves')   := add_person('Keanu', 'Reeves');
  p('adamson')  := add_person('Andrew', 'Adamson');
  p('phillips') := add_person('Todd', 'Phillips');
  p('phoenix')  := add_person('Joaquin', 'Phoenix');
  p('villeneuve') := add_person('Denis', 'Villeneuve');
  p('murphy')   := add_person('Cillian', 'Murphy');
  p('komasa')   := add_person('Jan', 'Komasa');
  p('bielenia') := add_person('Bartosz', 'Bielenia');
  p('mcconaughey') := add_person('Matthew', 'McConaughey');
  p('scott')    := add_person('Ridley', 'Scott');
  p('crowe')    := add_person('Russell', 'Crowe');
  p('lasseter') := add_person('John', 'Lasseter');

  credit(m('inception'), p('nolan'), 'DIRECTOR');
  credit(m('inception'), p('nolan'), 'WRITER');
  credit(m('inception'), p('dicaprio'), 'ACTOR', 'Dom Cobb');
  credit(m('matrix'), p('wachowski'), 'DIRECTOR');
  credit(m('matrix'), p('reeves'), 'ACTOR', 'Neo');
  credit(m('shrek'), p('adamson'), 'DIRECTOR');
  credit(m('joker'), p('phillips'), 'DIRECTOR');
  credit(m('joker'), p('phoenix'), 'ACTOR', 'Arthur Fleck');
  credit(m('dune2'), p('villeneuve'), 'DIRECTOR');
  credit(m('oppen'), p('nolan'), 'DIRECTOR');
  credit(m('oppen'), p('murphy'), 'ACTOR', 'J. Robert Oppenheimer');
  credit(m('corpus'), p('komasa'), 'DIRECTOR');
  credit(m('corpus'), p('bielenia'), 'ACTOR', 'Daniel');
  credit(m('interst'), p('nolan'), 'DIRECTOR');
  credit(m('interst'), p('mcconaughey'), 'ACTOR', 'Cooper');
  credit(m('gladiator'), p('scott'), 'DIRECTOR');
  credit(m('gladiator'), p('crowe'), 'ACTOR', 'Maximus');
  credit(m('gladiator'), p('phoenix'), 'ACTOR', 'Kommodus');
  credit(m('toystory'), p('lasseter'), 'DIRECTOR');

  -- ---------------------------------------------------------------- companies
  INSERT INTO company (tax_id, name, deployment_model, rental_limit, reservation_limit, created_on)
  VALUES ('6340000001', 'Wypożyczalnia Kadr', 'SHARED', 5, 3, DATE '2026-01-10')
  RETURNING company_id INTO v_kadr;
  INSERT INTO company (tax_id, name, deployment_model, rental_limit, reservation_limit, created_on)
  VALUES ('6310000002', 'Filmoteka Gliwice', 'SHARED', 4, 2, DATE '2026-02-01')
  RETURNING company_id INTO v_film;

  v_centrum := add_store(v_kadr, 'Kadr Centrum', 'ul. Mariacka 10', '40-014', 'Katowice');
  v_ligota  := add_store(v_kadr, 'Kadr Ligota', 'ul. Piotrowicka 45', '40-723', 'Katowice');
  v_chorzow := add_store(v_kadr, 'Kadr Chorzów', 'ul. Wolności 22', '41-500', 'Chorzów');
  v_gliwice := add_store(v_film, 'Filmoteka Rynek', 'Rynek 5', '44-100', 'Gliwice');

  add_prices(v_kadr);
  add_prices(v_film);

  -- employees and their accounts (login = e-mail)
  v_admin  := add_employee(v_kadr, v_centrum, NULL,    '80010112345', 'Marek', 'Nowicki', 'COMPANY_ADMIN', 'admin@kadr.pl');
  v_mgr1   := add_employee(v_kadr, v_centrum, v_admin, '85020223456', 'Katarzyna', 'Lis', 'STORE_MANAGER', 'kierownik.centrum@kadr.pl');
  v_mgr2   := add_employee(v_kadr, v_ligota,  v_admin, '86030334567', 'Paweł', 'Duda', 'STORE_MANAGER', 'kierownik.ligota@kadr.pl');
  v_mgr3   := add_employee(v_kadr, v_chorzow, v_admin, '87040445678', 'Agnieszka', 'Mazur', 'STORE_MANAGER', 'kierownik.chorzow@kadr.pl');
  v_clerk1 := add_employee(v_kadr, v_centrum, v_mgr1,  '95050556789', 'Ola', 'Kaczmarek', 'CLERK', 'lada.centrum@kadr.pl');
  v_clerk2 := add_employee(v_kadr, v_ligota,  v_mgr2,  '96060667890', 'Kuba', 'Zając', 'CLERK', 'lada.ligota@kadr.pl');
  v_clerk3 := add_employee(v_kadr, v_chorzow, v_mgr3,  '97070778901', 'Marta', 'Król', 'CLERK', 'lada.chorzow@kadr.pl');
  v_f_admin := add_employee(v_film, v_gliwice, NULL,     '78080889012', 'Jerzy', 'Wrona', 'COMPANY_ADMIN', 'admin@filmoteka.pl');
  v_f_clerk := add_employee(v_film, v_gliwice, v_f_admin, '99090990123', 'Iga', 'Sowa', 'CLERK', 'lada@filmoteka.pl');

  -- platform operator (no company)
  v_id := pkg_account.create_account('operator@cinerent.pl', c_hash, 'OPERATOR', p_confirmed => 'Y');

  -- ---------------------------------------------------------------- customers
  -- the same card number K100017 in two companies (ZBD, table "Fragment ekstensji")
  v_anna   := add_customer(v_kadr, 'K100017', 'Anna', 'Nowak', 'a.nowak@example.com', DATE '1994-03-12',
                           'ul. Słoneczna 3', '40-100', 'Katowice', '600100200');
  v_piotr  := add_customer(v_kadr, 'K100018', 'Piotr', 'Zieliński', 'pz@example.com', DATE '2009-07-30',
                           'ul. Dworcowa 1', '41-500', 'Chorzów', '600100201');
  v_ewa    := add_customer(v_kadr, 'K100019', 'Ewa', 'Kowalska', 'ewa.k@example.com', DATE '1981-11-02',
                           NULL, NULL, NULL, NULL);
  v_tomasz := add_customer(v_kadr, 'K100020', 'Tomasz', 'Wójcik', 't.wojcik@example.com', DATE '1990-06-18',
                           'ul. Kościuszki 77', '40-049', 'Katowice', '600100203');
  v_jan    := add_customer(v_film, 'K100017', 'Jan', 'Wiśniewski', 'jan.w@example.com', DATE '1975-05-21',
                           'ul. Zwycięstwa 8', '44-100', 'Gliwice', '600200300');

  v_id := pkg_account.create_account('a.nowak@example.com', c_hash, 'CUSTOMER',
                                     p_customer_id => v_anna, p_company_id => v_kadr, p_confirmed => 'Y');

  -- ---------------------------------------------------------------- copies
  -- barcodes: KDR (Wypożyczalnia Kadr), FLM (Filmoteka); 1 = Centrum, 2 = Ligota, 3 = Chorzów
  v_id := add_copy(v_kadr, 'KDR10001', m('inception'), v_centrum, 'DVD', 29.99);
  v_id := add_copy(v_kadr, 'KDR10002', m('inception'), v_centrum, 'BLU', 49.99);
  v_id := add_copy(v_kadr, 'KDR10003', m('matrix'),    v_centrum, 'DVD', 24.99);
  v_id := add_copy(v_kadr, 'KDR10004', m('shrek'),     v_centrum, 'DVD', 19.99);
  v_id := add_copy(v_kadr, 'KDR10005', m('joker'),     v_centrum, 'BLU', 49.99);
  v_id := add_copy(v_kadr, 'KDR10006', m('dune2'),     v_centrum, 'UHD', 119.99);
  v_id := add_copy(v_kadr, 'KDR10007', m('dune2'),     v_centrum, 'BLU', 69.99);
  v_id := add_copy(v_kadr, 'KDR10008', m('oppen'),     v_centrum, 'BLU', 69.99);
  v_id := add_copy(v_kadr, 'KDR10009', m('corpus'),    v_centrum, 'DVD', 29.99);
  v_id := add_copy(v_kadr, 'KDR10010', m('interst'),   v_centrum, 'BLU', 49.99);
  v_id := add_copy(v_kadr, 'KDR10011', m('gladiator'), v_centrum, 'DVD', 19.99);
  v_id := add_copy(v_kadr, 'KDR10012', m('toystory'),  v_centrum, 'DVD', 19.99);
  v_id := add_copy(v_kadr, 'KDR20001', m('inception'), v_ligota,  'DVD', 29.99);
  v_id := add_copy(v_kadr, 'KDR20002', m('oppen'),     v_ligota,  'UHD', 119.99);
  v_id := add_copy(v_kadr, 'KDR20003', m('shrek'),     v_ligota,  'DVD', 19.99);
  v_id := add_copy(v_kadr, 'KDR20004', m('matrix'),    v_ligota,  'BLU', 39.99);
  v_id := add_copy(v_kadr, 'KDR30001', m('joker'),     v_chorzow, 'DVD', 29.99);
  v_id := add_copy(v_kadr, 'KDR30002', m('gladiator'), v_chorzow, 'BLU', 39.99);
  v_id := add_copy(v_kadr, 'KDR30003', m('toystory'),  v_chorzow, 'DVD', 19.99);
  v_id := add_copy(v_film, 'FLM00001', m('inception'), v_gliwice, 'DVD', 29.99);
  v_id := add_copy(v_film, 'FLM00002', m('joker'),     v_gliwice, 'DVD', 29.99);
  v_id := add_copy(v_film, 'FLM00003', m('dune2'),     v_gliwice, 'BLU', 69.99);

  -- ---------------------------------------------------------------- history
  -- Anna: Matrix rented 10 days ago (7 days), not returned -> overdue by 3 days
  SELECT copy_id INTO v_copy FROM media_copy WHERE barcode = 'KDR10003';
  v_price := price_for(v_kadr, 'DVD', 'N');
  INSERT INTO rental (company_id, customer_id, employee_id, store_id, rented_at)
  VALUES (v_kadr, v_anna, v_clerk1, v_centrum, SYSTIMESTAMP - INTERVAL '10' DAY)
  RETURNING rental_id INTO v_rental;
  INSERT INTO rental_item (rental_id, copy_id, company_id, price_list_id, due_date, fee, late_fee_rate)
  VALUES (v_rental, v_copy, v_kadr, v_price, TRUNC(SYSDATE) - 3, 7.00, 2.00);
  UPDATE media_copy SET status = 'RENTED' WHERE copy_id = v_copy;
  INSERT INTO payment (company_id, rental_id, amount, paid_at, method, payment_type)
  VALUES (v_kadr, v_rental, 7.00, SYSTIMESTAMP - INTERVAL '10' DAY, 'CASH', 'RENTAL_FEE');

  -- Ewa: Shrek returned 3 days late, late fee 6.00 not paid (TC-03)
  SELECT copy_id INTO v_copy FROM media_copy WHERE barcode = 'KDR10004';
  INSERT INTO rental (company_id, customer_id, employee_id, store_id, rented_at)
  VALUES (v_kadr, v_ewa, v_clerk1, v_centrum, SYSTIMESTAMP - INTERVAL '20' DAY)
  RETURNING rental_id INTO v_rental;
  INSERT INTO rental_item (rental_id, copy_id, company_id, price_list_id, due_date, returned_at,
                           fee, late_fee_rate, late_fee)
  VALUES (v_rental, v_copy, v_kadr, v_price, TRUNC(SYSDATE) - 13,
          SYSTIMESTAMP - INTERVAL '10' DAY, 7.00, 2.00, 6.00);
  INSERT INTO payment (company_id, rental_id, amount, paid_at, method, payment_type)
  VALUES (v_kadr, v_rental, 7.00, SYSTIMESTAMP - INTERVAL '20' DAY, 'CARD', 'RENTAL_FEE');

  -- Anna: READY reservation of Interstellar in Kadr Centrum
  SELECT copy_id INTO v_copy FROM media_copy WHERE barcode = 'KDR10010';
  INSERT INTO reservation (company_id, customer_id, movie_id, store_id, copy_id,
                           reserved_at, notified_at, status)
  VALUES (v_kadr, v_anna, m('interst'), v_centrum, v_copy,
          SYSTIMESTAMP - INTERVAL '1' DAY, SYSTIMESTAMP - INTERVAL '2' HOUR, 'READY');
  UPDATE media_copy SET status = 'RESERVED' WHERE copy_id = v_copy;

  -- Tomasz: PENDING reservation of Oppenheimer in Kadr Ligota (queue, FR-18)
  -- (Ligota has Oppenheimer only on 4K UHD, Tomasz wants Blu-ray)
  INSERT INTO reservation (company_id, customer_id, movie_id, store_id, format_code, reserved_at, status)
  VALUES (v_kadr, v_tomasz, m('oppen'), v_ligota, 'BLU', SYSTIMESTAMP - INTERVAL '3' HOUR, 'PENDING');

  COMMIT;
  DBMS_OUTPUT.PUT_LINE('09_demo_data: OK (companies ' || v_kadr || ', ' || v_film || ')');
END;
/
