# Test Report – NewEra POS

Team D · Software Engineering · BUAA · Increment 3 (Implementation and test)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-22 | Alfonso | Structure of the report and owners of each section |
| 0.2 | 2026-12-22 | Yasmine | UC2 results (section 3.2) and the acceptance case TC-UC2-51 (section 4.2) |

This report gives the results of the tests of `test_plan.md`: what was run, on which environment, the results and the defects found. The test cases themselves stay in the test plan; here every case is named only by its ID.

## 1. Summary

Owner: Alfonso. *(Written last, from sections 3 to 6: total cases, Pass / Fail / Not run, open defects and whether the exit criteria of test plan §9 are met.)*

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit | | | | |
| Integration (SQLite, stubs) | | | | |
| Integration (PostgreSQL) | | | | |
| Acceptance | | | | |
| **Total** | | | | |

## 2. Test environment

Owner: Alfonso.

| Item | Value |
|---|---|
| Version under test | Commit of `main` used for the acceptance run |
| Java, Maven | Java 17, Maven 3 |
| Local database | SQLite |
| Store database | PostgreSQL 16 (`pos_test`), user `pos_register` |
| External systems | Stubs of the Payment Service, Accounting System, HR System and Catalog Source; simulated devices |
| Test data | `db/demo_data.sql` (`-Dpos.demo=true`) and the data of test plan §7 |
| Continuous integration | GitHub Actions: `mvn test` with a PostgreSQL service |

## 3. Results by use case

For each use case: number of cases by status, the cases that are not Pass with the reason, and the defects (section 5).

### 3.1 UC1 Process Sale (Alfonso)

### 3.2 UC2 Handle Returns (Yasmine)

UC2 has 56 cases in the test plan (section 5.3 and traceability 6.5): TC-UC2-01 to TC-UC2-53 and TC-API-30 to TC-API-32. All of them were run on 22 Dec with `mvn test` (Windows, JDK 21, Maven 3.9.9; BUILD SUCCESS), and all are **Pass**.

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit (fakes for the repositories, the store database, the devices) | 52 | 52 | 0 | 0 |
| Integration (system API with the real `ReturnHandler` and SQLite, TC-API-30 to TC-API-32) | 3 | 3 | 0 | 0 |
| Acceptance (TC-UC2-51, section 4.2) | 1 | 1 | 0 | 0 |
| **Total** | 56 | 56 | 0 | 0 |

Every requirement FR-20 to FR-29 and FR-77 (pending refunds, UC2 part) has at least one case that passes (test plan §6.5). Cases that are not Pass: none. No case of UC2 needs the PostgreSQL store database: the store database is a fake in the UC2 tests (DC-01).

What was added and checked in W14 and W15:
- the approval of a cash refund by a store manager (TC-UC2-40 to TC-UC2-43, TC-UC2-45, TC-UC2-46) and the status of a pending card refund (TC-UC2-42, TC-UC2-44, TC-UC2-49);
- the card refund with the Payment Service (TC-UC2-47 to TC-UC2-50): the transaction ID of the return and the payment reference are sent, never the card number, and a retry sends the same request;
- the pending refund mode of S-07 (`GET /api/returns/{id}/refund`, TC-UC2-52);
- FR-29: the receipt of a return shows the receipt number of the original sale (TC-UC2-53, TC-UC2-51).

Defects: see section 6. One defect of the screens was found while trying S-07 in the browser: the hint "No open cashier session" was shown for every 409 answer (for example "Store database not available"). It is fixed in commit `ec8c718`.

### 3.3 UC3 Process Rental (Avni)

### 3.4 UC4 Start Up and cashier session, storage (Josué)

### 3.5 UC5 Return Rental (Borja)

## 4. Acceptance run

Run on the whole POS (screens or system API, real handlers, SQLite, stubs) on 22 Dec, 18:00.

### 4.1 AC-01 to AC-05 (Avni)

| ID | Title | Result | Notes |
|---|---|---|---|
| AC-01 | Normal sale, credit card approved | | |
| AC-02 | Invalid item identifier | | |
| AC-03 | Cash payment with change | | |
| AC-04 | Credit card declined | | |
| AC-05 | Payment Service not available | | |

### 4.2 TC-UC2-51 (Yasmine)

| ID | Title | Result | Notes |
|---|---|---|---|
| TC-UC2-51 | Return of a sale paid in cash and of a sale paid by card, through the API with the simulators | Pass | `ReturnAcceptanceTest` (two tests: cash and card), run on 22 Dec |

How it runs: a tent (P-1001) is sold with the routes of `SaleController` and returned with the routes of `ReturnController`, on the same open session and the same local database (SQLite in memory with the test data). The payment methods are the real `CashPaymentMethod` and `CreditCardPaymentMethod`, with the simulated card reader, the simulated printer and `PaymentServiceStub`. Only the store database is a fake. The clock is the system clock, so the sale is a few seconds old (refund period of 30 days, BR-07).

Checked in both parts:
- **Cash:** the return is confirmed with the state `CASH_PAID`; `GET /api/returns/{id}/refund` answers `CASH_PAID` and the tender `CASH`.
- **Card:** the confirmation answers `CARD_REFUNDED`; the refund answers `CARD_REFUNDED` and the tender `CREDIT_CARD`; the Payment Service stub has approved the refund of the return.
- In both: the refund is the total of the sale, and the printed receipt of the return has the receipt number of the sale (FR-29) and its own receipt number.

### 4.3 TC-UC4-100 to TC-UC4-109 (Josué)

## 5. Whole suite with PostgreSQL (Borja, Josué)

Result of `mvn test` with the test database (tests run, failures, errors, skipped) and the PostgreSQL cases (for example TC-UC4-195 to 200).

## 6. Defects

Every defect found is an Issue on GitHub.

| Issue | Found by (case) | Description | Severity | Status |
|---|---|---|---|---|

## 7. Known limitations

What the tests showed and is not changed in this increment, with the reason.

| Limitation | Reason | Possible solution |
|---|---|---|
