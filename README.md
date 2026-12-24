# CineRent: platforma SaaS dla wypożyczalni filmów

Kod projektu zespołu 16 (Kacper Bołdak, Wojciech Górka) do przedmiotów
**Inżynieria oprogramowania** („Tworzenie oprogramowania dla wypożyczalni filmów”) i
**Zaawansowane bazy danych** („Tworzenie oprogramowania wraz z bazą danych dla wypożyczalni filmów”).

Zakres odpowiada raportowi 2 z IP (rozdziały 1-14) i raportowi 2 z ZBD (sekcje 1-11). Aplikacja ma architekturę
mikroserwisów sterowanych zdarzeniami (IP, rozdział 6): brama API, dziewięć serwisów Spring Boot, każdy z własnym
obrazem, kontenerem i potokiem CI, zdarzenia w Apache Kafka. Wszystkie serwisy korzystają z jednej bazy Oracle
(22 tabele, pakiety PL/SQL, VPD, wyzwalacze, widoki, zadania) i to baza pilnuje reguł biznesowych i współbieżności.

Nazwy w kodzie, plikach, tabelach i kolumnach są po angielsku, interfejs użytkownika i komunikaty po polsku
(IP 7.3, ZBD 3.2).

## Struktura repozytorium

```
cinerent/
├── docker-compose.yml           # cały system: brama, 9 serwisów, Kafka, Oracle, Mailpit, frontend, monitoring
├── pom.xml                      # Maven: wszystkie moduły Javy
├── db/                          # baza danych (część Data), bez zmian po przejściu na mikroserwisy
│   ├── 00_users_roles.sql … 09_demo_data.sql, install.sh
│   ├── docker/                  # skrypt startowy kontenera Oracle
│   ├── plans/plans.sql          # plany wykonania do sprawozdania z ZBD (sekcja 9)
│   └── tests/                   # testy utPLSQL
├── libs/
│   ├── common/                  # wspólny kod serwisów: JWT, kontekst firmy (VPD), PL/SQL, błędy Oracle, zdarzenia
│   └── test-support/            # Oracle i Kafka w Testcontainers, logowanie kont demonstracyjnych w testach
├── gateway/                     # Spring Cloud Gateway: jedyne wejście, routing, CORS, identyfikator korelacji
├── services/
│   ├── Dockerfile               # wspólny przepis obrazu, moduł w argumencie MODULE
│   ├── auth-service/            # logowanie, tokeny (FR-16, NFR-09)
│   ├── customer-service/        # klienci, karta, blokada (FR-10…FR-14)
│   ├── catalog-service/         # katalog, Oracle Text, dostępność (FR-01…FR-03)
│   ├── reservation-service/     # rezerwacje i kolejka (FR-17…FR-20)
│   ├── rental-service/          # wydania, zwroty, zaległości (FR-21…FR-26)
│   ├── payment-service/         # płatności kar (FR-25)
│   ├── platform-service/        # firmy-klienci (FR-32)
│   ├── notification-service/    # e-maile (FR-27)
│   └── audit-service/           # dziennik audytu audit.events (FR-30, NFR-14)
├── frontend/                    # React 19 + TypeScript (Vite, MUI): portal, lada, administracja, operator
├── ops/                         # Prometheus, Grafana, test dymny całego systemu
└── docs/                        # raporty i diagramy
```

Każdy serwis ma ten sam układ co moduł z raportu 1: kontroler REST, serwis z transakcją, repozytorium wywołujące
pakiet PL/SQL i modele. Doszły klasy publikujące i odbierające zdarzenia.

## Zdarzenia

Serwis publikuje zdarzenie dopiero po zatwierdzeniu transakcji w bazie (`EventPublisher`, `@TransactionalEventListener`),
więc odbiorca nie zareaguje na zmianę, która została wycofana. Kluczem wiadomości jest punkt i film albo klient,
dzięki czemu zdarzenia o tym samym egzemplarzu przychodzą w kolejności. Wiadomość, której serwis nie przetworzy
po trzech próbach, trafia do tematu z przyrostkiem `.dlq`.

| Temat | Producent | Zdarzenia | Odbiorcy |
|---|---|---|---|
| `account.events` | auth-service | LoginFailed | audit-service |
| `customer.events` | customer-service | CustomerRegistered, CustomerBlocked, CustomerUnblocked | notification-service (e-mail aktywacyjny), reservation-service (anuluje rezerwacje), audit-service |
| `reservation.events` | reservation-service, rental-service | ReservationCreated, ReservationCancelled, ReservationReady | notification-service, catalog-service, audit-service |
| `rental.events` | rental-service | RentalCheckedOut, CopyReturned, LateFeeCharged, CopyAdded, CopyMoved, PriceListChanged | notification-service, catalog-service, audit-service |
| `payment.events` | payment-service | PaymentRegistered | notification-service, audit-service |
| `audit.events` | audit-service | kopia wszystkich powyższych, 2 lata | odczyt przy kontroli |

Wyścig o ostatni egzemplarz rozstrzyga baza: `PKG_RESERVATION.RESERVE` bierze wolny egzemplarz zapytaniem
`FOR UPDATE SKIP LOCKED`, więc z dwóch równoczesnych rezerwacji jedna dostaje egzemplarz (READY), a druga czeka (PENDING).

## Uruchomienie (Docker)

Wymagany Docker z Compose v2 i ok. 12 GB wolnej pamięci RAM.

```bash
cp .env.example .env               # opcjonalnie: zmiana haseł
docker compose up -d --build
docker compose ps                  # oracle, kafka i serwisy: healthy
```

| Usługa | Adres |
|---|---|
| Aplikacja (panel ladowy, katalog, portal) | http://localhost:8081 |
| Brama API | http://localhost:8080 |
| Mailpit (wysłane e-maile) | http://localhost:8025 |
| Grafana (metryki serwisów) | http://localhost:3000 |
| Oracle Free | `localhost:1521/FREEPDB1` |

Kontener `oracle` przy pierwszym starcie uruchamia `db/install.sh`, który tworzy konta, schemat, pakiety, poprawki
i dane demonstracyjne (kilka minut). Serwisy startują, gdy baza i broker są gotowe, a brama, gdy serwisy są gotowe.
Ponowna instalacja od zera: `docker compose down -v && docker compose up -d`.

Istniejący wolumen bazy z raportu 2 (bez nowych kolumn i wyzwalaczy) aktualizuje skrypt migracji, bez utraty danych:

```bash
docker compose exec oracle /opt/cinerent/db/upgrade.sh iteration3
```

Wdrożenie nowej wersji jednego serwisu bez zatrzymywania pozostałych:

```bash
docker compose up -d --build --no-deps reservation-service
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh \
    --bootstrap-server kafka:9092 --describe --group reservation-service   # opóźnienie wraca do 0
```

Druga instancja serwisów domenowych (raport 3). Serwisy nie trzymają stanu w pamięci, więc druga kopia kontenera
dostaje część żądań z bramy (Docker DNS zwraca adresy obu kopii), a w grupie konsumentów Kafki połowę partycji:

```bash
docker compose up -d --no-deps --scale reservation-service=2 --scale rental-service=2 reservation-service rental-service
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh \
    --bootstrap-server kafka:9092 --describe --group reservation-service   # dwóch konsumentów, partycje podzielone
```

notification-service zostaje w jednej kopii, bo jego zadanie co minutę wysyła kolejkę e-maili.

## GitHub Codespaces (testy i obrona)

Repozytorium ma konfigurację `.devcontainer/devcontainer.json`, więc cały system da się uruchomić w przeglądarce
bez własnego serwera. Codespace potrzebuje maszyny 4 rdzenie / 16 GB (darmowy limit konta to 120 rdzeniogodzin
miesięcznie, czyli ok. 30 godzin takiej maszyny). Po zakończeniu pracy codespace należy zatrzymać, a po obronie usunąć.

1. *Code → Codespaces → Create codespace on main* (przy wyborze maszyny: 4-core).
2. W terminalu: `docker compose up -d --build --wait` (pierwszy start ok. 10 minut, instalacja bazy).
3. Zakładka *Ports*: port 8081 *Aplikacja* otwiera frontend, 8025 *Mailpit* pokazuje e-maile, np. link aktywacyjny.
   Do pokazania komisji na innym komputerze port 8081 można przełączyć na *Public*.

`postCreateCommand` zapisuje w `.env` adres `CINERENT_PORTAL_URL` przekierowanego portu 8081, dzięki czemu link
aktywacyjny w e-mailu prowadzi do codespace, a nie na `localhost`.

## Konta demonstracyjne

Hasło wszystkich kont: **`Cinerent2026!`**

| Login | Rola | Firma / punkt |
|---|---|---|
| `lada.centrum@kadr.pl` | pracownik punktu (CLERK) | Wypożyczalnia Kadr, Kadr Centrum |
| `lada.ligota@kadr.pl` | pracownik punktu | Kadr Ligota |
| `lada.chorzow@kadr.pl` | pracownik punktu | Kadr Chorzów |
| `kierownik.centrum@kadr.pl` | kierownik punktu (STORE_MANAGER) | Kadr Centrum |
| `admin@kadr.pl` | administrator firmy (COMPANY_ADMIN) | Wypożyczalnia Kadr |
| `lada@filmoteka.pl` | pracownik punktu | Filmoteka Gliwice, Rynek |
| `admin@filmoteka.pl` | administrator firmy | Filmoteka Gliwice |
| `operator@cinerent.pl` | operator platformy (PLATFORM_OPERATOR) | brak |
| `a.nowak@example.com` | klient | Wypożyczalnia Kadr |

Karty klientów Wypożyczalni Kadr: `K100017` Anna Nowak (zaległy „Matrix” KDR10003, rezerwacja „Interstellar”
do odbioru), `K100018` Piotr Zieliński (17 lat, „Joker” 18+ zostanie odrzucony), `K100019` Ewa Kowalska
(nieopłacona kara 6,00 zł), `K100020` Tomasz Wójcik. Egzemplarze: `KDR10001`…`KDR10012` (Centrum),
`KDR20001`…`KDR20004` (Ligota), `KDR30001`…`KDR30003` (Chorzów). Filmoteka Gliwice ma własnego klienta
o numerze karty `K100017` (Jan Wiśniewski): izolacja firm (VPD) sprawia, że każdy punkt widzi tylko swojego.

Przykładowe scenariusze w panelu ladowym (`lada.centrum@kadr.pl`):

1. **Wydanie**: karta `K100020`, egzemplarze `KDR10001` i `KDR10011`, potwierdzenie z terminami zwrotu (TC-01).
2. **Kara**: karta `K100019`, ostrzeżenie o karze 6,00 zł, wydanie możliwe po wpłacie (TC-03).
3. **Kategoria wiekowa**: karta `K100018`, egzemplarz `KDR10005` („Joker”, 18+), odmowa z wiekiem klienta (RB-09).
4. **Zwrot po terminie**: zakładka *Zwrot*, kod `KDR10003`, kara 6,00 zł za 3 doby (TC-05).
5. **Rezerwacja**: karta `K100017`, informacja o „Interstellar” (`KDR10010`) do odbioru. Wydanie tego egzemplarza innemu klientowi zostanie odrzucone (ORA-20014).
6. **Zaległości**: zakładka *Zaległości*, lista z telefonem klienta i naliczoną karą.

Portal klienta i panel administracyjny (raport 3):

7. **Rejestracja**: `/portal/1` → *Załóż konto*, formularz z hasłem min. 10 znaków (litera i cyfra) i zgodami.
   E-mail z linkiem aktywacyjnym (ważnym 48 h) trafia do Mailpit. Przed aktywacją logowanie jest odrzucane.
8. **Rezerwacja przez klienta**: po zalogowaniu (`a.nowak@example.com` albo nowe konto) w karcie filmu przycisk
   *Zarezerwuj* przy punkcie, lista i anulowanie w *Moje rezerwacje* (FR-07, FR-08).
9. **Egzemplarze i cennik**: `kierownik.centrum@kadr.pl` → *Administracja*, zakładki *Egzemplarze* (dodanie,
   przeniesienie do innego punktu) i *Cennik* (nowa wersja cen od wskazanej daty, bez zmiany starszych wypożyczeń).

## Tryb deweloperski

```bash
docker compose up -d oracle kafka mailpit           # baza i broker w kontenerach
mvn -q install -DskipTests                          # biblioteka libs/common w lokalnym repozytorium Mavena
SERVER_PORT=8085 mvn -pl services/rental-service spring-boot:run    # jeden serwis
cd frontend && npm ci && npm run dev                # port 5173, /api przekierowane na bramę :8080
```

API dodane w raporcie 3:

| Metoda i ścieżka | Rola | Działanie |
|---|---|---|
| `POST /api/registrations` | publiczne | rejestracja klienta w firmie portalu, odpowiedź 201 z numerem karty |
| `POST /api/auth/activate` | publiczne | potwierdzenie adresu e-mail tokenem z wiadomości |
| `GET /api/inventory/stores`, `GET /api/inventory/copies?storeId=&q=` | kierownik punktu | punkty i egzemplarze firmy |
| `POST /api/inventory/copies`, `POST /api/inventory/copies/{kod}/move` | kierownik punktu | nowy egzemplarz, przeniesienie |
| `GET`, `POST /api/inventory/price-list` | kierownik punktu | cennik i nowa wersja cen |

Zmienne serwisów: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET` (min. 32 znaki),
`SERVER_PORT`, a w notification-service także `MAIL_HOST` i `MAIL_PORT`, w customer-service `CINERENT_PORTAL_URL`
(adres frontendu w linku aktywacyjnym). Brama: adresy serwisów
(`RENTAL_SERVICE_URL` itd.) i `CINERENT_CORS_ALLOWED_ORIGINS` (domyślnie `https://neomat-prog.github.io`).
CORS obsługuje tylko brama: potrzebuje go frontend na GitHub Pages (`.github/workflows/pages.yml`, adres bramy
w zmiennej repozytorium `VITE_API_URL`).

## Testy

| Poziom | Polecenie | Zakres |
|---|---|---|
| Frontend | `cd frontend && npm test` | komunikaty błędów ORA-200xx po polsku, skaner, formaty, panel wydania (UC-02), rejestracja i reguła hasła |
| Serwisy, jednostkowe | `mvn test` | tłumaczenie błędów Oracle, JWT, serwis i kontroler wypożyczeń, regresja BUG-03, CORS bramy |
| Serwisy, integracyjne | `mvn verify -Pit` (wymaga Dockera) | Oracle Free i Kafka w Testcontainers: TC-01…TC-11, RB-09, izolacja firm, audyt |
| Jeden serwis | `mvn -pl services/reservation-service -am verify -Pit` | testy tylko tego serwisu |
| Baza, utPLSQL | `UTPLSQL_DIR=... db/install.sh`, potem `sqlplus cinerent/...@... @db/tests/_run.sql` | pkg_rental, wyzwalacze RB-09, RB-12, RB-13 |
| Cały system | `docker compose up -d --build --wait && ops/smoke.sh` | logowanie, katalog, wydanie i zwrot przez bramę, zdarzenie w audit.events |

| Test | Gdzie |
|---|---|
| TC-01…TC-08, RB-09 | `services/rental-service/.../RentalScenariosIT.java` |
| TC-06 (klienci i katalog) | `CustomerIT`, `CatalogIT` |
| TC-09 wyścig o ostatni egzemplarz, TC-11 blokada klienta anuluje rezerwacje | `services/reservation-service/.../ReservationEventsIT.java` |
| TC-10 zwrot przydziela egzemplarz kolejce i wysyła e-mail | `services/notification-service/.../ReturnToQueueSendsEmailIT.java` |
| Odświeżenie dostępności po zdarzeniu | `CatalogIT` |
| Kopia zdarzeń w dzienniku audytu | `services/audit-service/.../AuditForwarderIT.java` |
| Rejestracja w portalu, wiek poniżej 16 lat, powtórzony e-mail | `services/customer-service/.../RegistrationIT.java` |
| Zdenormalizowane sumy klienta zgodne z pozycjami i wpłatami | `RentalScenariosIT` (`pkg_maintenance.reconcile_customer_totals`) |

## Potoki GitHub Actions

| Plik | Kiedy | Co robi |
|---|---|---|
| `ci.yml` | push, pull request | Osobne zadanie dla każdego zmienionego serwisu i bramy: testy jednostkowe i integracyjne, na gałęzi `main` obraz w GitHub Container Registry. Do tego frontend i instalacja bazy z testami utPLSQL |
| `e2e.yml` | push do `main`, ręcznie | `docker compose up` całego systemu i `ops/smoke.sh` |
| `pages.yml` | push do `main` | frontend na GitHub Pages |
| `plans.yml` | ręcznie, zmiana w `db/plans/` | plany wykonania zapytań Q1…Q6 do sprawozdania z ZBD |
| `security.yml` | push, pull request, co tydzień | CodeQL (Java, TypeScript), Trivy: podatności bibliotek i obrazów, sekrety w kodzie, `npm audit` |

Dependabot (`.github/dependabot.yml`) co tydzień otwiera pull requesty z nowymi wersjami bibliotek Mavena, npm,
obrazów Dockera i akcji. Poprawki bezpieczeństwa otwiera od razu, a CI sprawdza je tymi samymi testami.

## Denormalizacja sum klienta

Kolumny `CUSTOMER.UNPAID_LATE_FEES`, `OUTSTANDING_BALANCE` i `OPEN_ITEMS` przechowują sumy, które wcześniej były
liczone przy każdym wydaniu z pozycji wypożyczeń i wpłat. Aktualizują je wyzwalacze `RENTAL_ITEM_BALANCE_TRG`
i `PAYMENT_BALANCE_TRG` w tej samej transakcji, a zadanie `CINERENT_RECONCILE_TOTALS` co noc porównuje je z
agregatami. Ręczne sprawdzenie (0 oznacza brak rozbieżności):

```sql
SET SERVEROUTPUT ON
SELECT pkg_maintenance.reconcile_customer_totals('N') FROM dual;
```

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
| ORA-20022…20026 | BUSINESS_RULE | anonimizacja, zwrot, zgody RODO, cykl gatunków, przełożony z innej firmy |
