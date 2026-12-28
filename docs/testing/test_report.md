# Test Report – NewEra POS

Team D · Software Engineering · BUAA · Increment 3 (Implementation and test)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-22 | Alfonso | Structure of the report and owners of each section |
| 0.2 | 2026-12-22 | Yasmine | UC2 results (section 3.2) and the acceptance case TC-UC2-51 (section 4.2) |
| 0.3 | 2026-12-22 | Borja | UC5 (§3.5), whole suite with PostgreSQL (§5), defects of UC5 and of the storage (§6) and their limitations (§7) |
| 0.4 | 2026-12-22 | Yasmine | S-07 tried in the browser with PostgreSQL (§4.2), its defect D-5 (§6, Issue #77) and the limit of the demo without PostgreSQL (§7) |
| 0.5 | 2026-12-22 | Josué | UC4 and storage results (§3.4), my run of the whole suite (§5) and defects D-6, D-7 and D-8 (§6) |
| 0.6 | 2026-12-22 | Avni | Acceptance run AC-01 to AC-05 with `SaleAcceptanceTest` (§4.1) |
| 0.7 | 2026-12-22 | Avni | UC3 results (§3.3) |
| 0.8 | 2026-12-23 | Alfonso | Summary (§1), version under test (§2) and UC1 results (§3.1) |
| 0.9 | 2026-12-23 | Josué | Issue number of D-8 (§6) |
| 1.0 | 2026-12-26 | Borja | Results after the last fixes: S-09 tried in the browser (§4.4), last run of the whole suite (§5), defect D-9 (§6), limitations (§7) and the totals (§1, §3) |
| 1.1 | 2026-12-28 | Borja | NFR-20: inspection of the stored payment data, met only in part (§1, §7) |

This report gives the results of the tests of `test_plan.md`: what was run, on which environment, the results and the defects found. The test cases themselves stay in the test plan; here every case is named only by its ID.

## 1. Summary

Owner: Alfonso. From sections 3 to 6.

| Level | Cases | Pass | Partly | Fail | Not run |
|---|---|---|---|---|---|
| Unit | 307 | 307 | 0 | 0 | 0 |
| Integration (SQLite, stubs, system API) | 47 | 47 | 0 | 0 | 0 |
| Integration (PostgreSQL) | 8 | 8 | 0 | 0 | 0 |
| Acceptance | 17 | 9 | 3 | 0 | 5 |
| **Total** | **379** | **371** | **3** | **0** | **5** |

| Use case | Cases | Pass | Partly | Not run |
|---|---|---|---|---|
| UC1 Process Sale | 33 | 33 | 0 | 0 |
| UC2 Handle Returns | 57 | 57 | 0 | 0 |
| UC3 Process Rental | 60 | 60 | 0 | 0 |
| UC4 Start Up and cashier session | 191 | 183 | 3 | 5 |
| UC5 Return Rental | 38 | 38 | 0 | 0 |

- **No case fails.** `mvn test` on the last `main` of 22 Dec (`0532281`) runs 597 tests with 0 failures; GitHub Actions runs them with the PostgreSQL service, so none is skipped there. After the fixes of 26 Dec there are 599 tests, with 0 failures and none skipped (section 5).
- **Defects:** 9 found (section 6), all fixed: 8 in W15 and D-9 in W16. For D-7 (Issue #78) the menu uses the new status since `355121e`.
- **One *Must* requirement is met only in part:** NFR-20. No card data is kept, but the payment data that is stored is not encrypted yet (section 7).
- **Not fully run:** 8 acceptance cases of UC4 (TC-UC4-100, 101, 102, 103, 104, 105, 108, 109). The stubs can be set to "no answer" or to a delay only in test code, so each of them is covered by an automated test instead (section 4.3).
- **Exit criteria (test plan §9):** UC1, UC2, UC3 and UC5 meet them: every case is run and passes, and no `bug` Issue is open. UC4 meets them except that 8 acceptance cases are not run in full; every *Must* requirement of UC4 has at least one case that passes. The *Should* requirement FR-59 is met only in part (section 7).

## 2. Test environment

Owner: Alfonso.

| Item | Value |
|---|---|
| Version under test | `main` of 22 Dec: the acceptance run on `f845954` (AC-01 to AC-05) and on `ec8c718` to `0532281` (the other cases); last whole run of W15 on `0532281`. W16: `44933f0` with the fix of D-9 (sections 4.4 and 5) |
| Java, Maven | Java 17, Maven 3 |
| Local database | SQLite |
| Store database | PostgreSQL 16 (`pos_test`), user `pos_register` |
| External systems | Stubs of the Payment Service, Accounting System, HR System and Catalog Source; simulated devices |
| Test data | `db/demo_data.sql` (`-Dpos.demo=true`) and the data of test plan §7 |
| Continuous integration | GitHub Actions: `mvn test` with a PostgreSQL service |

## 3. Results by use case

For each use case: number of cases by status, the cases that are not Pass with the reason, and the defects (section 6).

### 3.1 UC1 Process Sale (Alfonso)

UC1 has 33 cases: the unit cases TC-UC1-01 to TC-UC1-24 (test plan §5.2), the system API cases TC-API-01 to TC-API-04 (`SaleControllerTest`) and the acceptance cases AC-01 to AC-05 (section 4.1). All of them were run on 22 Dec with `mvn test` and by GitHub Actions (TC-UC1-24 on 26 Dec, section 5), and all are **Pass**.

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit, domain classes (`SaleTest`, `PaymentMethodsTest`; TC-UC1-01 to TC-UC1-14) | 14 | 14 | 0 | 0 |
| Unit, `SaleHandler` with fakes (`SaleHandlerTest`; TC-UC1-15 to TC-UC1-24) | 10 | 10 | 0 | 0 |
| Integration, system API with the real `SaleHandler` and SQLite (`SaleControllerTest`; TC-API-01 to TC-API-04) | 4 | 4 | 0 | 0 |
| Acceptance (`SaleAcceptanceTest`; AC-01 to AC-05, section 4.1) | 5 | 5 | 0 | 0 |
| **Total** | **33** | **33** | **0** | **0** |

- **Covered:** contracts 1 to 4 and 31 to 33, the main success scenario with cash, card and check, and the extensions 4a, 6a, 7a, 9a, 9b1a, 9b2a, 9b2b and 11c; through the API also the price override by a store manager (`403` without approval), the removal of a line, the cancel of a sale and the tenders of the configuration.
- **Cases that are not Pass:** none. TC-API-01 to TC-API-04 are in the tests but not yet in the tables of the test plan.
- **Defects:** D-8 (section 6), found by Yasmine in a case of UC4: the system API read a bare number as an amount. It is shared by every route with an amount, the payment of a sale included, and is fixed with a check in TC-API-02. D-9 (section 6): a sale that was left with the back button blocked the next sale; fixed in W16 with TC-UC1-24.

### 3.2 UC2 Handle Returns (Yasmine)

UC2 has 57 cases in the test plan (section 5.3 and traceability 6.5): TC-UC2-01 to TC-UC2-54 and TC-API-30 to TC-API-32. They were run on 22 Dec with `mvn test` (Windows, JDK 21, Maven 3.9.9; BUILD SUCCESS), and TC-UC2-54 (defect D-9) on 26 Dec (section 5). All are **Pass**.

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit (fakes for the repositories, the store database, the devices) | 53 | 53 | 0 | 0 |
| Integration (system API with the real `ReturnHandler` and SQLite, TC-API-30 to TC-API-32) | 3 | 3 | 0 | 0 |
| Acceptance (TC-UC2-51, section 4.2) | 1 | 1 | 0 | 0 |
| **Total** | 57 | 57 | 0 | 0 |

Every requirement FR-20 to FR-29 and FR-77 (pending refunds, UC2 part) has at least one case that passes (test plan §6.5). Cases that are not Pass: none. No case of UC2 needs the PostgreSQL store database: the store database is a fake in the UC2 tests (DC-01).

What was added and checked in W14 and W15:
- the approval of a cash refund by a store manager (TC-UC2-40 to TC-UC2-43, TC-UC2-45, TC-UC2-46) and the status of a pending card refund (TC-UC2-42, TC-UC2-44, TC-UC2-49);
- the card refund with the Payment Service (TC-UC2-47 to TC-UC2-50): the transaction ID of the return and the payment reference are sent, never the card number, and a retry sends the same request;
- the pending refund mode of S-07 (`GET /api/returns/{id}/refund`, TC-UC2-52);
- FR-29: the receipt of a return shows the receipt number of the original sale (TC-UC2-53, TC-UC2-51).

Defects: see section 6. One defect of the screens was found while trying S-07 in the browser: the hint "No open cashier session" was shown for every 409 answer (for example "Store database not available"). It is defect D-5 (section 6, Issue #77) and is fixed in commit `ec8c718`.

### 3.3 UC3 Process Rental (Avni)

UC3 has 60 cases in the test plan (section 5.5 and traceability 6.6): TC-UC3-01 to TC-UC3-49, TC-API-20 to TC-API-24 and TC-UC3-INT-01 to TC-UC3-INT-06. All of them were run on 22 Dec by GitHub Actions on the push of `f845954` (`mvn -B test`, BUILD SUCCESS), and all are **Pass**.

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit, domain classes (`RentalLineItemTest` 5, `RentalTest` 11, `CustomerTest` 2, `ItemAndProductDescriptionTest` 3; TC-UC3-01 to TC-UC3-21) | 21 | 21 | 0 | 0 |
| Unit, `RentalHandler` with fakes (`RentalHandlerTest`; TC-UC3-22 to TC-UC3-49) | 28 | 28 | 0 | 0 |
| Integration, system API with the real `RentalHandler` and SQLite (`RentalControllerTest`; TC-API-20 to TC-API-24) | 5 | 5 | 0 | 0 |
| Integration, real SQLite repositories (`RentalWithSqliteTest`; TC-UC3-INT-01 to TC-UC3-INT-06) | 6 | 6 | 0 | 0 |
| **Total** | 60 | 60 | 0 | 0 |

Every requirement FR-30 to FR-39 of UC3 has at least one case that passes (test plan §6.6). Cases that are not Pass: none. No case of UC3 needs the PostgreSQL store database: the store database is a fake that can be down (DC-01); the rental across registers is tested in UC5 (`RentalConflictFlowTest`).

What the cases check, in short:
- the rules of a rental: periods of 1, 3 or 7 days (BR-15), fee = fee per day x days, due date, deposit not taxed (BR-10), a customer with an overdue rental refused (BR-12), only Available items (BR-11);
- the payment of a rental with the payment methods of UC1: cash with change, a declined card, a card without an answer that is voided before another tender (IR-15), and the cancel (FR-36);
- what a rental saves in the local database: transaction, line, payment, new customer, Accounting record and the record for the store database (TC-UC3-INT-01), and nothing for a refused or cancelled rental (TC-UC3-INT-02);
- the store database down (local hold, AD-05) and the Tax Calculator down (default tax rate and `tax_to_correct`, IR-05).

Not covered by a case of UC3: an approved card (FR-64), a check (FR-65) and a card that cannot be read (FR-67) for a rental. They use the same payment methods as a sale, which are tested in UC1 (approved card TC-UC1-11, card that cannot be read TC-UC1-12, check in `PaymentMethodsTest`) and in the acceptance run (AC-01, section 4.1).

Defects: none found in UC3 in W15. In W16, D-9 (section 6): a rental that was left with the back button blocked the next rental; fixed, and TC-UC3-28 and TC-API-20 now check it. In W14, TC-UC3-INT-05 showed that the test data had no `default_tax_rate`, so the default tax rate could not be read when the Tax Calculator was down; Borja added it to the test data (commit `c472f55`). In W14 the UC3 tests were also reviewed and 11 tests that only checked a getter or repeated another test were removed.

### 3.4 UC4 Start Up and cashier session, storage (Josué)

UC4 has 191 cases in the test plan (section 5.1 and the system API cases TC-API-40 to TC-API-48 and TC-API-60 to TC-API-70). The cases of the plan were run on 22 Dec with `mvn test` (Windows, Maven; BUILD SUCCESS, 591 tests, 0 failures, 0 errors, 62 skipped: the tests that need PostgreSQL, section 5). The 10 acceptance cases were run by hand on the demo (section 4.3).

| Level | Cases | Pass | Partly | Fail | Not run |
|---|---|---|---|---|---|
| Unit (fakes for the repositories, the store database, the stubs) | 154 | 154 | 0 | 0 | 0 |
| Integration with SQLite (TC-UC4-212) | 1 | 1 | 0 | 0 | 0 |
| Integration with PostgreSQL (TC-UC4-195 to TC-UC4-200) | 6 | 6 | 0 | 0 | 0 |
| System API (TC-API-40 to TC-API-48, TC-API-60 to TC-API-70) | 20 | 20 | 0 | 0 | 0 |
| Acceptance (TC-UC4-100 to TC-UC4-109, section 4.3) | 10 | 2 | 3 | 0 | 5 |
| **Total** | **191** | **183** | **3** | **0** | **5** |

- **Covered:** start-up, login (also with the local employee list), opening and closing cash, the review of a session with a difference above 5.00, the background jobs (copy down and sending up), the status of the external systems, the reprints, the 12 operations of the store manager and the routes of the session and of the manager.
- **PostgreSQL:** the six cases of `ManagerHandlerWithStoreTest` (holds, tax rate, review of a session, catalog import, store database down) pass on a PostgreSQL 16 store database (Haifa, 22 Dec). They found defect D-6.
- **Cases that are not Pass:** TC-UC4-100, 101 and 109 are Partly (the screens were not used, section 4.3). TC-UC4-102, 103, 104, 105 and 108 are Not run: the stubs can be set to "no answer" or to a delay only in test code; each one is covered by an automated test (section 4.3).
- **Defects:** D-6, D-7 and D-8 of section 6, fixed in W15.

### 3.5 UC5 Return Rental (Borja)

| Level | Cases | Pass | Fail | Not run |
|---|---|---|---|---|
| Unit (TC-UC5-01 to TC-UC5-26, TC-UC5-33) | 27 | 27 | 0 | 0 |
| Integration with SQLite and the stubs (TC-UC5-27, TC-UC5-29 to TC-UC5-31, TC-API-10 to TC-API-13) | 8 | 8 | 0 | 0 |
| Integration with PostgreSQL (TC-UC5-28, TC-UC5-32) | 2 | 2 | 0 | 0 |
| Acceptance on the screen S-09 (TC-UC5-34, section 4.4) | 1 | 1 | 0 | 0 |
| **Total** | **38** | **38** | **0** | **0** |

- **Covered:** the main success scenario, the extensions 5a, 5b, 6a, 7a, 7a1, 7b, 8a, 9b2a, 9b2b and 9c, and the reprint of 11a.
- **Defects found:** D-1, D-2 and D-4 of section 6, fixed in W15, and D-9, fixed in W16.
- **Acceptance:** TC-UC5-34 runs UC5 on the screens, from the rental to the receipt (section 4.4). The extensions 7a1, 9b2a and 9b2b are not in it, because the stubs can be set to "no answer" or to refuse a refund only in test code; they are covered by TC-UC5-13, TC-UC5-23 and TC-UC5-24.
- **FR-59 is met in part:** the receipt on the screen (S-06) has every field, but the printed one does not. The printer prints the item, the deposit, the days late, the late fee, its tax and the refund. It does not print the rental, due and return dates, the condition or the amount kept (section 7). It is a *Should* requirement.

## 4. Acceptance run

Run on the whole POS (screens or system API, real handlers, SQLite, stubs) on 22 Dec, 18:00.

### 4.1 AC-01 to AC-05 (Avni)

| ID | Title | Result | Notes |
|---|---|---|---|
| AC-01 | Normal sale, credit card approved | Pass | Total 172.10 (tax 13.11); card approved with the last 4 digits 4242 only; the sale is saved; stock P-1001 4 → 3 and P-1002 10 → 8; the receipt shows the card tender, the total and only 4242 |
| AC-02 | Invalid item identifier | Pass | `P-9999` answers 404 `UNKNOWN_ITEM` "Unknown item P-9999" and no line is added; the next item is line 2, subtotal 124.49, and the sale is paid |
| AC-03 | Cash payment with change | Pass | Cash 100.00 is refused (422 `WRONG_AMOUNT`) and nothing is saved; cash 200.00 is approved with change 27.90 and the drawer opened; the receipt shows 200.00 tendered and 27.90 change |
| AC-04 | Credit card declined | Pass | Card with a `DECLINE` token: DECLINED "insufficient funds"; nothing saved, stock unchanged (4 and 10), no receipt; then cash 200.00 completes the sale |
| AC-05 | Payment Service not available | Pass | Two tests. The Payment Service answers after the timeout: NOT_AVAILABLE, nothing saved, the failed call is logged without card data. Then (a) the retry with the same transaction ID is approved with one authorization only (`AUTH000001`), or (b) cash completes the sale |

How it runs: `SaleAcceptanceTest` (6 tests: AC-01 to AC-04 and two for AC-05), the same way as TC-UC2-51. A sale of the test data (P-1001 x 1 and P-1002 x 2) is made with the routes of `SaleController` and the real `SaleHandler`, on the local database (SQLite in memory with the test data), with the Tax Calculator stub, the real `CashPaymentMethod` and `CreditCardPaymentMethod`, the simulated card reader and printer, and the Payment Service stub behind the real `PaymentServiceAdapter`. Each case checks the answer that the cashier gets and what the POS saved, printed and took from the stock.

Run on 22 Dec: by GitHub Actions on the push of `f845954` (`mvn -B test` with the PostgreSQL service): `SaleAcceptanceTest` 6 tests, 0 failures; whole suite 597 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS.

Differences from the written cases (test plan §5.6):
- AC-05: the adapter has a timeout of 0.3 s in the test instead of the 10 s of `PaymentServiceAdapter.TIMEOUT`, so the test does not wait 10 s; the stub answers after 2 s. The behaviour is the same.
- The cases check the answers of the system API, not the text on the screen (for example the message of AC-05 that the card payment is not available). The Accounting record of AC-01 is not checked here; it is checked by the tests of the repository (`SqliteTransactionRepositoryTest`).

### 4.2 TC-UC2-51 (Yasmine)

| ID | Title | Result | Notes |
|---|---|---|---|
| TC-UC2-51 | Return of a sale paid in cash and of a sale paid by card, through the API with the simulators | Pass | `ReturnAcceptanceTest` (two tests: cash and card), run on 22 Dec |

How it runs: a tent (P-1001) is sold with the routes of `SaleController` and returned with the routes of `ReturnController`, on the same open session and the same local database (SQLite in memory with the test data). The payment methods are the real `CashPaymentMethod` and `CreditCardPaymentMethod`, with the simulated card reader, the simulated printer and `PaymentServiceStub`. Only the store database is a fake. The clock is the system clock, so the sale is a few seconds old (refund period of 30 days, BR-07).

Checked in both parts:
- **Cash:** the return is confirmed with the state `CASH_PAID`; `GET /api/returns/{id}/refund` answers `CASH_PAID` and the tender `CASH`.
- **Card:** the confirmation answers `CARD_REFUNDED`; the refund answers `CARD_REFUNDED` and the tender `CREDIT_CARD`; the Payment Service stub has approved the refund of the return.
- In both: the refund is the total of the sale, and the printed receipt of the return has the receipt number of the sale (FR-29) and its own receipt number.

S-07 in the browser, by hand: the screen of the return was tried on 22 Dec (by Haifa, on her computer) with a temporary PostgreSQL store database (empty, with the schema and the permissions only), the demo data (`-Dpos.demo=true`) and the cashier `E-100`. Result: **Pass**.

| Sale | Return | Refund | Result |
|---|---|---|---|
| R01-000002, tent, 97.41 €, cash | R01-000004 | in cash | Pass |
| R01-000003, tent, 97.41 €, card | R01-000005 | on the card | Pass |

Both return receipts show "Original sale R01-00000x" (FR-29). In the local database the refunds are `CASH_PAID` and `CARD_REFUNDED`, and the menu showed the store database online. Note for the run on the store database: with an empty store database nothing is sent up (the session cannot be written without the register R01, and a sale waits until the products are there); the POS keeps everything in its queue and sends it when the store database has the register and the catalog.

### 4.3 TC-UC4-100 to TC-UC4-109 (Josué)

Run by hand on 22 Dec with the demo data (`-Dpos.demo=true`), the local SQLite database, the stubs wired in `PosApplication` and no PostgreSQL (the POS goes on with its local copy). The requests were sent to the API with `curl.exe` (no screens); the database was read with Python `sqlite3`. The amounts of the API are strings in currency units (`"100.00"`), not cents.

| ID | Title | Result | Notes |
|---|---|---|---|
| TC-UC4-100 | Main scenario: start-up, login, opening cash, session open | Partly | `POST /api/startup` `200` with `OK` and register `R01`; login `201` with the cashier name; opening cash `"100.00"` `200` with a session ID. In `cashier_session`: employee `E-100`, register `R01`, start time set, opening cash 10000 cents, no end time. S-02 (name and register ID on the screen) was not checked: no screens. |
| TC-UC4-101 | Restart after a crash ends the open session as interrupted | Partly | Session open (opening cash 100.00) and a sale with one line open; the java process was killed with `Stop-Process`. After the restart without deleting the database and `POST /api/startup` `200`: the old session has `end_time` = time of the restart, `is_interrupted` = 1 and no closing cash; the row counts and the stock of every table are the same as before the crash. Opening cash before a new login gives `409` `NOT_LOGGED_IN`; after a new login a new session opens (`200`). Not fully checked: the accounting queue was empty, so its order was not tested; the open sale is only in memory, so nothing of it is in the database. |
| TC-UC4-102 | Accounting System not available at start-up | Not run | The stub must answer "no answer" (`setOffline`), which only test code can set; the demo has no route or option for it. Covered at unit level by `AccountingSenderTest` (TC-UC4-134, 135) and `SessionHandlerTest` (TC-UC4-18); no test with three records at start-up. |
| TC-UC4-103 | Accounting System does not acknowledge a record | Not run | The stub must acknowledge only after a retry (`setDelay` or `setOffline` in test code). Covered by `AccountingSystemAdapterTest` (comment TC-UC4-103) and `AccountingSenderTest` (TC-UC4-132, 136, 137). |
| TC-UC4-104 | Login with the local employee list while the HR System is not available | Not run | The HR stub must be set to "no answer" (`setOffline`), not possible from the running demo. Covered by `SessionHandlerTest` (TC-UC4-23, 28); `SessionControllerTest.loginWithHrSystemDown` covers only the case without a local list (`503`). |
| TC-UC4-105 | Local employee list older than the maximum age | Not run | Needs the HR stub in "no answer" and a list of a given age, as for TC-UC4-104. Covered by `SessionHandlerTest` (TC-UC4-25, 26, 27). |
| TC-UC4-106 | Closing with a difference above 5.00: review by a store manager | Pass | Run by Haifa on 22 Dec with a PostgreSQL store database (registers R01 and R02, catalog), demo data. Opening cash 100.00, one cash sale of 97.41, counted 187.41: expected 197.41, difference -10.00; confirm-close answers `toReview` true; after the sync the session is in the list of the manager `E-200`; the first review gives `200` and the store database has `to_review` false, reviewer, time and reason; the second review gives `409` `NOT_TO_REVIEW`; a cashier PIN gives `403`; the list is empty after the review. Remarks: confirm-close answers only `toReview` true, the warning text is shown by S-03 from this field (`system_interfaces.md` §3 says "`toReview` true and a warning"); the amounts of the steps differ from the 20.00 sale written in the case (sale of one tent 97.41), the difference is the same -10.00. |
| TC-UC4-107 | Closing is refused while a transaction is open | Pass | Sale with one line (P-1001) not paid: `POST /api/sessions/current/close` `409` `TRANSACTION_OPEN`, no drawer line in the log. After `DELETE /api/sales/{id}` (`204`) the close answers `200` `OPENED`; the log has one line `Cash drawer opened ... by E-100, reason CLOSING_COUNT` (IR-14). The session was still open after the `409`. |
| TC-UC4-108 | The login screen does not wait for the background jobs | Not run | Needs the HR, Payment Service and catalog-source stubs with delays (`setDelay`), only possible in test code. No automated test measures the time of the answer; `SessionHandlerTest` (TC-UC4-18) checks that a failing job is logged and the start-up goes on. |
| TC-UC4-109 | The PIN is never in the log or in the database | Partly | The PINs of `E-100` and `E-200` are not found in the program output of the four runs, and not found in the SQLite file (every cell of every table, and the raw bytes of the file). `employee_copy` has only `pin_hash` and `pin_salt`. In the code, the PIN is only a parameter of `HRSystem.checkEmployee` and `EmployeeEntry.pinMatches`; `SessionController` returns and logs no PIN. Only the scenario of TC-UC4-100 (and of 101 and 107) was run: the scenarios of TC-UC4-104 and 106 were not, so the wrong-PIN and offline paths were not checked in the log. |

### 4.4 TC-UC5-34 (Borja)

Run on 26 Dec with the demo data (`-Dpos.demo=true`) on the screens S-01, S-02, S-08, S-05, S-09 and S-06, in Chromium driven by a script that clicks and types as the cashier, once without the store database and once with PostgreSQL 16. After every step the local database was read, and at the end the store database.

| Step | Result | Notes |
|---|---|---|
| Rental returned 2 days late, paid in cash (7a) | Pass | `KY-0001`, found by its customer (5b) and by its serial number: late fee 50.00 and tax 4.13 kept from the deposit of 100.00, refund 45.87 in cash; the kayak is available |
| No open rental for the code (5a), cancel (8a) | Pass | With the store database "No open rental for this item"; without it "Store database not available", because another register could have the rental. After the cancel the item is still rented and nothing is saved |
| Damaged item (6a) | Pass | No confirmation without a description; a wrong PIN is refused; after the approval of `E-200` the deposit of 100.00 is kept and the kayak is under maintenance |
| Rental paid by card, returned on time | Pass | Found by the receipt number; refund 80.00, `CARD_REFUNDED` |
| Rental paid by check (9c) | Pass | The store manager approves the refund of 80.00 in cash, with the reason |
| Late fee above the deposit (7b) | Pass | 6 days late (the date of the rental was changed in the database): 62.38 still due, paid with 100.00, change 37.62 |
| Print again and Reprint last receipt (11a) | Pass | From S-06 after every rental return, and from S-02 after the last one |
| Records in the store database | Pass | The five rental returns and their refunds are there, no item is on hold and each item has the right status |
| S-09 left with the back button or reloaded | Pass after the fix | Defect D-9 (section 6). The same was tried on S-04, S-07 and S-08 |

The POS was the manual build of section 5, with the small replacement of the Javalin server.

## 5. Whole suite with PostgreSQL (Borja, Josué)

| Run | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| Whole suite with PostgreSQL 16 (Borja, 22 Dec, `main` at ec8c718 with the W15 changes of the storage) | 589 | 0 | 0 | 0 |
| of these, the tests that need PostgreSQL | 62 | 0 | 0 | 0 |
| Whole suite with `mvn test`, without PostgreSQL (Josué, 22 Dec, Windows) | 591 | 0 | 0 | 62 |
| Whole suite with PostgreSQL 16 after the last fixes (Borja, 26 Dec, `44933f0` with the fix of D-9) | 599 | 0 | 0 | 0 |

The tests that need PostgreSQL are `JdbcStoreDatabaseSyncTest` (50), `ManagerHandlerWithStoreTest` (6), `RegisterToStoreFlowTest` (4) and `RentalConflictFlowTest` (2). The register connects as `pos_register`, so they also show that the permissions of `store_permissions.sql` are enough. Without a PostgreSQL server they are skipped.

**How the runs of Borja were made.** They were a manual build (Java 17, JUnit 5.10), not `mvn test`, and the system API tests used a small replacement of the Javalin server. The run with Maven and the real Javalin is the one of GitHub Actions, which runs `mvn -B test` with a PostgreSQL service on every push.

## 6. Defects

Every defect found is an Issue on GitHub.

| Issue | Found by (case) | Description | Severity | Status |
|---|---|---|---|---|
| D-1 | TC-UC5-28 | A rental returned at another register stayed open in the local database of its own register. It could be returned a second time there, and the store database then refused that record and all the records after it | High | Fixed in W15 |
| D-2 | TC-UC5-27, TC-UC2-53 | "Print again" of S-06 answered 404 after a return or a rental return, because only sales and rentals were read back by their number (FR-29, FR-59) | High | Fixed in W15 |
| D-3 | TC-UC4-203, TC-UC4-204 | The second conflict of one rental, and a conflict of a rental that was already returned, could not be resolved: the answer was "store database not available" | Medium | Fixed in W15 |
| D-4 | TC-UC5-27 | "Reprint last receipt" of S-02 found no receipt when the last transaction was a rental return | Medium | Fixed in W15 |
| D-5 | S-07 (manual trial, Issue #77) | The hint "No open cashier session" was shown for every 409 answer of the return screen (for example "Store database not available"), because `noSessionText` of `app.js` added it to every 409 except three | Low | Fixed in W15 (`ec8c718`) |
| D-6 | TC-UC4-163 (found while writing TC-UC4-195 to TC-UC4-200 with PostgreSQL) | The hold of an item that was rented at the same register could be removed: `findOpenRentalOfItem` of the store database sees only the rentals of the other registers | Medium | Fixed in W15 |
| D-7 | S-02 (manual trial by Haifa, Issue #78) | `GET /api/refunds` did not list the card refunds that the Payment Service refused (`NEEDS_APPROVAL`), so the store manager could not find them to approve the payment in cash | Medium | Fixed in W15 (TC-UC4-164, TC-UC4-212, TC-API-47) |
| D-8 | TC-UC4-100 (found by Yasmine) | The API read a bare number as an amount in euros (`{"amount": 10000}` was 10000.00) instead of answering 400, although the amounts are strings (`"100.00"`) | Low | Fixed in W15 (`ApiJson`, TC-API-02) |
| D-9 | TC-UC5-34 | A sale, a rental or a rental return that was left without finishing it (back button, or S-09 reloaded) stayed open in the POS: the next one was refused ("is still open") and the session could not be closed (409) until the POS was started again. A return (S-07) did not block the next one, but it blocked the close of the session | High | Fixed in W16: starting a new one cancels the one that was left (TC-UC1-24, TC-UC2-54, TC-UC3-28, TC-UC5-33) |

D-1 to D-4, D-6 and D-9 were found and fixed on the same day, before an Issue was opened. D-5 has the Issue #77 and D-7 the Issue #78. D-8 has the Issue #79 (found by Yasmine, fixed by Alfonso in `54b92e1`).

## 7. Known limitations

What the tests showed and is not changed in this increment, with the reason.

| Limitation | Reason | Possible solution |
|---|---|---|
| A card refund that never reached the Payment Service stays `PENDING` for ever: `checkRefundStatus` (UC2, UC5) only asks for the status, and the Payment Service answers `PROCESSING` for a refund that it does not know | The rule is never to pay cash while the result is unknown (FR-55) | Send the refund again with the same transaction ID, which never refunds twice (IR-02) |
| The expected cash of the session does not count a cash refund that is approved after the return was saved, nor the cash refund of a closed rental conflict, so closing the session shows a difference | The session counts the transactions made in it, and the approval only adds a row to `refund_status` | Add the approved cash refunds of the session to the expected cash |
| Stored payment data is not encrypted (NFR-20, *Must*). Inspection of 28 Dec, by reading the code and the database after a card sale: `payment` has only the last 4 digits, the authorization code and the payment reference, in plain text; the card token is neither in the database nor in the output of the POS | The encryption step of AD-09 was not written in the repositories; it was found after the code freeze of 26 Dec | Encrypt `authorization_code`, `payment_reference` and the `reference` of `refund_status` in the repositories, with a key in the configuration of the register (AD-09). For the data that is sent, the connection to the store database is encrypted with `sslmode=require`: tried with PostgreSQL 16 and TLS 1.3 |
| The printed receipt of a rental return does not have every field of FR-59 (the screen S-06 shows them all) | The printed receipt has only description, quantity, price and amount in each line | Add the dates, the condition and the amount kept to the lines of the receipt |
| The screen of the return (S-07) cannot be tried in the demo without the PostgreSQL store database | A return needs the quantities already returned at the other registers (review #70 E-2); when the store database does not answer, the return is refused | `src/main/resources/db/demo_data_store.sql` (W16) has the demo data for a PostgreSQL store database; S-07 and S-09 were tried with it |
