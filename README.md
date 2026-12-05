# CineRent – platforma SaaS dla wypożyczalni filmów

Kod projektu zespołu 16 (Kacper Bołdak, Wojciech Górka) do przedmiotów
**Inżynieria oprogramowania** („Tworzenie oprogramowania dla wypożyczalni filmów”) i
**Zaawansowane bazy danych** („Tworzenie oprogramowania wraz z bazą danych dla wypożyczalni filmów”).

Zakres odpowiada raportowi 1 z IP (rozdziały 1–10) i raportowi 1 z ZBD (sekcje 1–7):
pełna baza danych (19 tabel encji z modelu ER oraz 3 tabele techniczne: historia statusu i punktu egzemplarza, kolejka e-maili; pakiety PL/SQL, VPD, wyzwalacze, widoki, zadania, poprawki BUG-01–BUG-05)
oraz **przyrost 1** aplikacji: logowanie, wydanie i zwrot przy ladzie, lista zaległości, katalog z dostępnością.

Zgodnie z decyzją zapisaną w raportach (IP 3.4 i 7.3, ZBD 3.2) nazwy w kodzie, plikach, tabelach i kolumnach
są po angielsku; interfejs użytkownika i komunikaty są po polsku.

## Struktura repozytorium

```
cinerent/
├── docker-compose.yml          # frontend, backend, oracle-free, mailpit
├── db/
│   ├── 00_users_roles.sql      # tablespace, profil haseł, role, konta (jako SYS)
│   ├── 01_schema.sql           # tabele, klucze, CHECK, indeksy, Oracle Text
│   ├── 02_security.sql         # kontekst RENTAL_CTX, polityki VPD, audyt
│   ├── 03_packages/            # pkg_rental, pkg_reservation, pkg_customer, pkg_payment, ...
│   ├── 04_triggers.sql         # historia egzemplarza, RB-09, RB-12, RB-13, RB-14
│   ├── 05_views.sql            # v_availability, v_customer, v_overdue, raporty
│   ├── 06_jobs.sql             # DBMS_SCHEDULER: wygasanie rezerwacji, przypomnienia
│   ├── 07_accounts.sql         # USER_ACCOUNT + pkg_account (BUG-02)
│   ├── 08_fixes_iteration1.sql # BUG-04 (listing 5 raportu IP); BUG-05 w pkg_rental
│   ├── 09_demo_data.sql        # dane demonstracyjne
│   ├── install.sh              # instalacja wszystkich skryptów po kolei
│   ├── docker/                 # skrypt startowy kontenera Oracle
│   └── tests/                  # testy utPLSQL
├── backend/                    # Spring Boot 4, Java 21, Maven
│   └── src/main/java/pl/cinerent/
│       ├── common/             # bezpieczeństwo (JWT), kontekst firmy, błędy Oracle
│       ├── catalog/  customers/  rentals/  payments/  notifications/  platform/
├── frontend/                   # React 19 + TypeScript (Vite, MUI, React Router)
│   └── src/{portal,counter,admin,operator,shared}/
└── docs/                       # diagramy z raportów (ArchiMate, UML, ER)
```

## Uruchomienie (Docker)

Wymagany Docker z Compose v2 i ok. 4 GB wolnej pamięci RAM.

```bash
cp .env.example .env          # opcjonalnie: zmiana haseł
docker compose up -d --build
docker compose logs -f oracle # pierwsze uruchomienie: utworzenie bazy i instalacja schematu (kilka minut)
```

| Usługa | Adres |
|---|---|
| Aplikacja (panel ladowy, katalog, portal) | http://localhost:8081 |
| API + Swagger UI | http://localhost:8080/swagger-ui.html |
| Mailpit (wysłane e-maile) | http://localhost:8025 |
| Oracle Free | `localhost:1521/FREEPDB1` |

Kontener `oracle` przy pierwszym starcie uruchamia `db/install.sh`, który tworzy konta, schemat,
pakiety, poprawki iteracji 1 i dane demonstracyjne. Backend startuje dopiero, gdy schemat jest gotowy.
Ponowna instalacja od zera: `docker compose down -v && docker compose up -d`.

## Konta demonstracyjne

Hasło wszystkich kont: **`Cinerent2026!`**

| Login | Rola | Firma / punkt |
|---|---|---|
| `lada.centrum@kadr.pl` | pracownik punktu (CLERK) | Wypożyczalnia Kadr – Kadr Centrum |
| `lada.ligota@kadr.pl` | pracownik punktu | Kadr Ligota |
| `lada.chorzow@kadr.pl` | pracownik punktu | Kadr Chorzów |
| `kierownik.centrum@kadr.pl` | kierownik punktu (STORE_MANAGER) | Kadr Centrum |
| `admin@kadr.pl` | administrator firmy (COMPANY_ADMIN) | Wypożyczalnia Kadr |
| `lada@filmoteka.pl` | pracownik punktu | Filmoteka Gliwice – Rynek |
| `admin@filmoteka.pl` | administrator firmy | Filmoteka Gliwice |
| `operator@cinerent.pl` | operator platformy (PLATFORM_OPERATOR) | – |
| `a.nowak@example.com` | klient | Wypożyczalnia Kadr |

Karty klientów Wypożyczalni Kadr: `K100017` Anna Nowak (zaległy „Matrix” KDR10003, rezerwacja „Interstellar”
do odbioru), `K100018` Piotr Zieliński (17 lat – „Joker” 18+ zostanie odrzucony), `K100019` Ewa Kowalska
(nieopłacona kara 6,00 zł), `K100020` Tomasz Wójcik. Egzemplarze: `KDR10001`–`KDR10012` (Centrum),
`KDR20001`–`KDR20004` (Ligota), `KDR30001`–`KDR30003` (Chorzów). Filmoteka Gliwice ma własnego klienta
o numerze karty `K100017` (Jan Wiśniewski) – izolacja firm (VPD) sprawia, że każdy punkt widzi tylko swojego.

Przykładowe scenariusze w panelu ladowym (`lada.centrum@kadr.pl`):

1. **Wydanie** – karta `K100020`, egzemplarze `KDR10001` i `KDR10011` → potwierdzenie z terminami zwrotu (TC-01).
2. **Kara** – karta `K100019` → ostrzeżenie o karze 6,00 zł; wydanie możliwe po wpłacie (TC-03).
3. **Kategoria wiekowa** – karta `K100018`, egzemplarz `KDR10005` („Joker”, 18+) → odmowa z wiekiem klienta (RB-09).
4. **Zwrot po terminie** – zakładka *Zwrot*, kod `KDR10003` → kara 6,00 zł za 3 doby (TC-05).
5. **Rezerwacja** – karta `K100017` → informacja o „Interstellar” (`KDR10010`) do odbioru; wydanie tego egzemplarza innemu klientowi zostanie odrzucone (ORA-20014).
6. **Zaległości** – zakładka *Zaległości* → lista z telefonem klienta i naliczoną karą.

## Uruchomienie bez Dockera (tryb deweloperski)

```bash
# 1. baza: dowolna instancja Oracle AI Database 26ai (Free wystarczy), PDB np. FREEPDB1
SYS_PASSWORD=... DB_CONNECT=localhost:1521/FREEPDB1 db/install.sh

# 2. backend (port 8080)
cd backend && mvn spring-boot:run

# 3. frontend (port 5173, /api przekierowane na 8080)
cd frontend && npm ci && npm run dev
```

Zmienne backendu: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (min. 32 znaki), `MAIL_HOST`, `MAIL_PORT`,
`NOTIFICATIONS_ENABLED`, `CINERENT_CORS_ALLOWED_ORIGINS` (domyślnie `https://neomat-prog.github.io`). CORS potrzebuje
tylko frontend na GitHub Pages (`.github/workflows/pages.yml`, adres API w zmiennej repozytorium `VITE_API_URL`);
w dev Vite przekierowuje `/api`, w Dockerze NGINX serwuje oba z jednego adresu.

## Testy

| Poziom | Polecenie | Zakres |
|---|---|---|
| Frontend | `cd frontend && npm test` | komunikaty błędów ORA-200xx po polsku, skaner, formaty, panel wydania (UC-02) |
| Backend – jednostkowe | `cd backend && mvn test` | tłumaczenie błędów Oracle, JWT, serwis i kontroler wypożyczeń, regresja BUG-03 |
| Backend – integracyjne | `cd backend && mvn verify -Pit` | Oracle Free w Testcontainers: TC-01–TC-08, RB-09, izolacja firm (wymaga Dockera) |
| Baza – utPLSQL | `UTPLSQL_DIR=... db/install.sh`, potem `sqlplus cinerent/...@... @db/tests/_run.sql` | pkg_rental, wyzwalacze RB-09, RB-12, RB-13 |

Potok CI (`.github/workflows/ci.yml`) uruchamia wszystkie trzy zestawy przy każdym pushu i pull requeście.

## Powiązanie z raportami

| Element raportu | Gdzie w kodzie |
|---|---|
| IP 7.2 / ZBD 6.5 – konta, role, najmniejsze uprawnienia | `db/00_users_roles.sql`, granty na końcu skryptów |
| IP 7.2 / ZBD 6.6 – izolacja firm (VPD, RB-11) | `db/02_security.sql`, `CompanyContextDataSource` |
| IP listing 2 – specyfikacja PKG_RENTAL | `db/03_packages/pkg_rental.pks` |
| IP listing 3 – CompanyContextDataSource (poprawka BUG-03) | `backend/.../common/db/CompanyContextDataSource.java` |
| IP listing 5 – poprawka BUG-04 | `db/08_fixes_iteration1.sql` |
| IP listing 6 – fragment CHECK_OUT (poprawka BUG-05) | `db/03_packages/pkg_rental.pkb` |
| BUG-02 – konta użytkowników | `db/07_accounts.sql`, `common/security` |
| Kody błędów ORA-20010–ORA-20026 → komunikaty | `pkg_rental.pks`, `OracleErrorTranslator`, `frontend/src/shared/errors.ts` |
| TC-01–TC-08 (IP rozdz. 9) | `backend/src/test/java/pl/cinerent/it/RentalScenariosIT.java`, `db/tests` |
| Przyrost 1: panel ladowy, katalog | `frontend/src/counter`, `frontend/src/portal` |
| Panel administracyjny (przyrosty 2–3) | `frontend/src/admin` – na razie zaślepka |

## Kody błędów bazy

| Kod | Nazwa w API | Znaczenie |
|---|---|---|
| ORA-20010 | NOT_AVAILABLE | egzemplarz nie jest dostępny |
| ORA-20011 | LIMIT_EXCEEDED | przekroczony limit wypożyczeń (RB-06) |
| ORA-20012 | UNPAID_BALANCE | nieopłacona kara (RB-08) |
| ORA-20013 | AGE_RATING | kategoria wiekowa (RB-09) |
| ORA-20014 | RESERVED_FOR_OTHER | egzemplarz zarezerwowany dla innego klienta |
| ORA-20015 | CUSTOMER_BLOCKED | klient zablokowany |
| ORA-20016 | NOT_FOUND | nie znaleziono |
| ORA-20017 | NOT_RENTED | egzemplarz nie jest wypożyczony |
| ORA-20018 | NO_PRICE | brak cennika |
| ORA-20019 | CANNOT_EXTEND | nie można przedłużyć |
| ORA-20020 | INVALID_STATE | niedozwolona zmiana stanu |
| ORA-20021 | TOO_YOUNG | klient poniżej 16 lat |
| ORA-20022–20026 | BUSINESS_RULE | anonimizacja, zwrot, zgody RODO, cykl gatunków, przełożony z innej firmy |
# projekt-inzynieria-oprogramowania
