# Test Plan – NewEra POS

Team D · Software Engineering · BUAA · Increment 3 (Implementation and test)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-07 | Yasmine Chkoundali, Josué | First draft: scope, test levels, tools, test case template, traceability of the FR and NFR to the test levels, schedule |
| 0.1.1 | 2026-12-08 | Josué | Test cases of UC4 (section 5.1) and traceability of UC4 (section 6.4) |
| 0.1.2 | 2026-12-08 | Alfonso | Unit test cases of UC1 (section 5.2) |
| 0.1.3 | 2026-12-08 | Yasmine | Unit test cases of UC2 (section 5.3) and traceability of UC2 (section 6.5); the example of section 5 is renumbered TC-UC2-40 |
| 0.1.4 | 2026-12-08 | Alfonso | Unit test cases of UC5 (section 5.4) |
| 0.1.5 | 2026-12-12 | Avni | Unit test cases of UC3 (section 5.5.1) |
| 0.1.6 | 2026-12-12 | Avni | System API and SQLite integration test cases of UC3 (sections 5.5.2 and 5.5.3) |
| 0.1.7 | 2026-12-12 | Avni | Acceptance test cases AC-01 to AC-05 of SRS §4.1 with the test data and the stubs (section 5.6) |
| 0.1.8 | 2026-12-12 | Avni | Traceability of UC3 (section 6.6) |
| 0.1.9 | 2026-12-13 | Yasmine | UC2 W14: cases TC-UC2-40 to TC-UC2-46 (approval of a cash refund, refund status, check) and the system API cases TC-API-30 to TC-API-32 written and passing; traceability of UC2 updated |
| 0.1.10 | 2026-12-13 | Yasmine | UC2 W14: card refund cases TC-UC2-47 to TC-UC2-50 written and passing (the transaction ID is a parameter of `PaymentMethod.refund`); the acceptance case is TC-UC2-51 (planned) |
| 0.1.11 | 2026-12-14 | Josué | UC4 W14: cases of the background jobs, system status, pending refunds, reprints and the store manager functions (section 5.1.3) and the system API cases TC-API-40 to TC-API-48 and TC-API-60 to TC-API-70; traceability (section 6.4.1) |
| 0.1.12 | 2026-12-15 | Yasmine | UC2 W14: `GET /api/returns/{id}/refund` (pending refund mode of S-07) with TC-UC2-52; TC-API-30 and TC-API-32 extended |
| 0.1.13 | 2026-12-22 | Josué | UC4 W15: TC-UC4-163 (hold of an item rented at the same register is kept) and the integration cases TC-UC4-195 to TC-UC4-200 of the store manager operations with the real store database (`ManagerHandlerWithStoreTest`) |
| 0.1.14 | 2026-12-22 | Yasmine | UC2 W15: TC-UC2-53 (FR-29, receipt number of the original sale on the return receipt) |
| 0.1.15 | 2026-12-22 | Yasmine | UC2 W15: acceptance case TC-UC2-51 (return of a sale paid in cash and of a sale paid by card through the API with the simulators) written and passing |
| 0.1.16 | 2026-12-22 | Borja | UC5: the cases of the W14 code TC-UC5-16 to TC-UC5-26 and TC-API-10 to TC-API-13, and the W15 cases TC-UC5-27 to TC-UC5-32 (section 5.4); UC4: refund and Accounting record of a closed rental conflict, TC-UC4-201 to TC-UC4-211 (section 5.1.3) |
| 0.1.17 | 2026-12-22 | Josué | UC4 W15: `GET /api/refunds` also lists `NEEDS_APPROVAL`: TC-UC4-164, TC-UC4-212 and TC-API-47 extended (FR-77); money in the steps of TC-UC4-100 and TC-UC4-106 written as the API takes it (`"100.00"`, not cents) |
| 0.1.18 | 2026-12-22 | Josué | UC4 W15: my case of the refused refunds is TC-UC4-212 (TC-UC4-201 to TC-UC4-211 are Borja's); status of TC-UC4-100 to 109 from the manual run (test report 4.3); TC-UC4-164, TC-UC4-212 and TC-API-47 Pass after `mvn test` |
| 0.1.19 | 2026-12-22 | Avni | AC-01 to AC-05 Pass after the acceptance run with `SaleAcceptanceTest` (section 5.6) |
| 0.1.20 | 2026-12-26 | Borja | Defect D-9 (a transaction left without finishing it): TC-UC1-24, TC-UC2-54 and TC-UC5-33, new result of TC-UC3-28 and TC-API-20; acceptance case of UC5 on the screens, TC-UC5-34 (section 5.4.3) |

> **Status: v0.1 (W13).** This is the first version of the plan. The list of test cases per requirement (section 6.2) is completed in v0.2 (W14); the results go into the test report (W15).

## 1. Purpose

This plan says **what** we test, **how**, **with which tools**, **who** writes the tests and **when** a requirement counts as verified. It follows the verification methods of the SRS (§4: Inspection, Demonstration, Test, Analysis) and gives the test cases a common form, so that every test can be traced to a requirement.

Inputs: [SRS](../requirements/SRS.md) (FR, NFR, IR, DR, BR, acceptance criteria of §4.1), [operation contracts](../design/operation_contracts.md), [detailed design](../design/detailed_design.md), [architecture](../design/architecture.md) and the task plan of the week (`plans/task_plan_W13.md`).

## 2. Scope

### 2.1 In scope

| Item | Tested through |
|---|---|
| UC1 Process Sale, UC2 Handle Returns, UC3 Process Rental, UC4 Start Up (with Close session), UC5 Return Rental | Unit, integration and acceptance tests (sections 3 and 6) |
| The layers of the architecture (AD-01): `ui.api`, `application`, `domain`, `technical` | Unit tests per class; integration tests per use case |
| The external systems (Payment Service, Accounting System, Tax Calculator, HR System, store database) | Simulators and stubs (DC-01); integration tests of the adapters (timeouts, no answer, errors: NFR-19, IR-01 to IR-10) |
| The local database (SQLite) and the store database (PostgreSQL) | Tests with the test data in `tests/resources/db` |
| Quality requirements that can be measured | Performance, security and availability checks (section 6.3) |

### 2.2 Out of scope

- The real external systems: they are not available to the team (DC-01). Their behaviour is the one described in `system_interfaces.md`, simulated.
- Real hardware (scanner, printer, card reader, drawer): shown with simulators (IR-11 to IR-14, Demonstration).
- Load tests beyond the reference setup of NFR-01 and NFR-02.
- Tests of the web browser itself; the screens are checked against the prototype (inspection and demonstration).

## 3. Test levels

| Level | What is tested | Who writes it | Where | When |
|---|---|---|---|---|
| **Unit test** | One class or one method, with fakes instead of the database and the external systems (DC-01) | The member who writes the class: at least one unit test for every class pushed | `tests/java/<same package as the class>` | From W13, with the code |
| **Integration test** | Several classes together: a handler with the domain and a fake repository; an adapter with its stub; the repositories with the SQLite test database | The owner of the use case; adapters and databases by their owners (Haifa, Borja) | `tests/java/.../integration` | W14 |
| **System / acceptance test** | A whole scenario of a use case through the API (`ui.api`), with the simulated external systems and the test data. The criteria are the Given / When / Then of SRS §4.1 and the same kind of criteria written for UC2 to UC5 | Test owners (section 8) | `tests/java/.../acceptance` | W14 and W15 |
| **Inspection and demonstration** | Requirements that cannot be tested automatically: screens against the prototype (NFR-13 to NFR-18), receipts (FR-71), code review for PIN hash and data (NFR-08, NFR-11, NFR-12, NFR-20), devices (IR-11 to IR-14) | The team, in pairs: one does it, one checks | Checklists in `docs/testing/` | W15 |

The pyramid we aim for: many unit tests, fewer integration tests, one acceptance test for every main scenario and for the most important extensions of every use case.

## 4. Tools and environment

| Need | Tool |
|---|---|
| Language and build | Java 17, Maven (AD-03) |
| Unit and integration tests | JUnit 5, run with `mvn test` (Maven Surefire) |
| Fakes and stubs | Hand-written classes that implement the interfaces of `application.interfaces` (no mocking library for now); the stubs of Haifa for the external systems |
| Databases | SQLite (local) and PostgreSQL (store); test data in `tests/resources/db`, loaded by the scripts of Borja (`src/main/resources/db`) |
| API tests | Javalin test tools or plain HTTP calls on `localhost:7070` against the running POS |
| Coverage (optional, W14) | JaCoCo report of the unit tests; we decide in W14 if we set a threshold |
| Defects | GitHub Issues with the label `bug`: title with the requirement ID, steps, expected and actual result, commit |
| Test cases | Java test classes. Name of a test method: `TC_<ID>_<what>`; the test case number is also in a comment on the line above |

**Rules**
- `mvn test` must pass before every push. A test that fails because of someone else's change is reported in an Issue, not commented out.
- A test never depends on another test or on the order of the tests. Every test creates its own data.
- No test uses the real time or the real network: the clock and the external systems are faked (timeouts of NFR-19 are tested with a stub that answers late or never).
- A test never writes or logs a PIN or a full card number (NFR-08, NFR-11).

## 5. Test case template

Every test case is described in this form (in the Javadoc of the test method, or in a table of the use case document when it is a manual test):

| Field | Content |
|---|---|
| **ID** | `TC-<use case>-<number>`, for example `TC-UC2-04`. Acceptance criteria of UC1 already have the IDs `AC-01` to `AC-05` and `TC-01` to `TC-16` in SRS §4.1: we keep them. For manual tests of the quality requirements: `TC-NFR-<number>` |
| **Title** | One line: what is checked |
| **Requirements** | FR, NFR, IR, DR or BR covered (traceability) |
| **Level** | Unit, integration, acceptance, inspection or demonstration |
| **Preconditions** | Session open, test data used (item IDs, stock, simulator behaviour) |
| **Steps** | The calls or the actions, in order |
| **Expected result** | What the system returns and what is stored, printed or sent afterwards |
| **Data** | Values used (amounts in cents, IDs) |
| **Status** | Not run / Pass / Partly / Fail, with the date and the commit of the last run |

Example (UC2, Contract 9):

| Field | Content |
|---|---|
| ID | TC-UC2-40 |
| Title | The manager approves a cash refund after a declined card refund |
| Requirements | FR-25, FR-26, NFR-07, NFR-08 |
| Level | Integration |
| Preconditions | Return saved, card refund `NEEDS_APPROVAL`; manager `M1` with the correct PIN |
| Steps | `approveCashRefund("M1", pin, "card declined")` |
| Expected result | A new `refund_status` row `CASH_PAID` with `approved_by = M1` and the reason; the `Refund` row is unchanged; the drawer is opened; the PIN is not logged |
| Status | Not run |

### 5.1 Test cases of UC4 Start Up and cashier session (Josué)

Owner: Josué. The unit cases below are written in the tests of the W13 code (one test method per case, named `TC_UC4_<number>_<what>`, with the case number in the comment above it). They use fakes for the repositories and the external systems (DC-01). The integration and acceptance cases of 5.1.2 are planned for W14 with the simulators. Contracts 16 to 21 and 29 and the extensions of UC4 (`*a`, 2a, 3a, 3b, 6a, 6b, 6c, 8a, close session 2a, 3a, 4a, 4b) are covered; the table of 6.4 shows which case covers which requirement.

#### 5.1.1 Unit cases (level: unit; status: Not run until `mvn test` has run with the final code)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC4-01 | Start-up with data available answers OK with the register ID and starts the background jobs | FR-41, FR-42 | `SessionHandlerTest` | Pass |
| TC-UC4-02 | The product catalog is not available: error, no login, nothing changes | 2a, FR-41 | `SessionHandlerTest` | Pass |
| TC-UC4-03 | The stored data cannot be read: error, no login (2a, FR-41); the warning has no personal data | – | `SessionHandlerTest` | Pass |
| TC-UC4-04 | A session left open by a failure is ended as interrupted at the restart, without closing cash | *a, FR-63, FR-48 | `SessionHandlerTest` | Pass |
| TC-UC4-05 | No open session after a failure: no session is closed | – | `SessionHandlerTest` | Pass |
| TC-UC4-06 | An open card authorization is voided and removed; one that cannot be voided stays for the next start-up | IR-15 | `SessionHandlerTest` | Pass |
| TC-UC4-07 | When the Payment Service is not available the authorization is not removed | IR-15, AD-07 | `SessionHandlerTest` | Pass |
| TC-UC4-08 | The local employee list is replaced after a successful connection to the HR System | FR-46, IR-09 | `SessionHandlerTest` | Pass |
| TC-UC4-09 | When the HR System is not available the local list is kept as it is | IR-09 | `SessionHandlerTest` | Pass |
| TC-UC4-10 | A valid new catalog file is written to the store database, without a store manager | IR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-11 | A valid catalog while the store database is down: warning, the previous catalog is kept | IR-17, AD-05 | `SessionHandlerTest` | Pass |
| TC-UC4-12 | A rejected file or an unreachable file location: warning with the reason, nothing is written | IR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-13 | No new file: nothing is written and nothing is logged | IR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-14 | The import uses the file and the last imported file of the settings | IR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-15 | A hold of a rental that is not open any more is released locally and in the store database | Contract 16, F-8 | `SessionHandlerTest` | Pass |
| TC-UC4-16 | A hold of a rental that is still open stays | Contract 16 | `SessionHandlerTest` | Pass |
| TC-UC4-17 | An open rental of the item with ANOTHER transaction ID does not keep the hold | Contract 16 | `SessionHandlerTest` | Pass |
| TC-UC4-18 | A background job that fails does not stop the start-up and is logged without data | NFR-02, NFR-08 | `SessionHandlerTest` | Pass |
| TC-UC4-20 | A valid cashier is accepted; the cashier waits for the opening cash, no session exists yet | FR-40, FR-43, FR-44 | `SessionHandlerTest` | Pass |
| TC-UC4-21 | Unknown employee, inactive employee and wrong PIN are all refused with the same reason | 6a, 6b | `SessionHandlerTest` | Pass |
| TC-UC4-22 | A store manager is not a cashier: refused as in 6a | – | `SessionHandlerTest` | Pass |
| TC-UC4-23 | HR System not available: the local list is used and the warning has the date of its last update | 6c, FR-45 | `SessionHandlerTest` | Pass |
| TC-UC4-24 | HR System not available and no local list: refused (6c2) | – | `SessionHandlerTest` | Pass |
| TC-UC4-25 | The local list is older than the maximum age: no offline login, even with the right PIN | Contract 17, E-6 | `SessionHandlerTest` | Pass |
| TC-UC4-26 | A list that is exactly as old as the maximum age is still accepted (the limit is "older than") | – | `SessionHandlerTest` | Pass |
| TC-UC4-27 | The maximum age is a setting, not a fixed number | Contract 17 | `SessionHandlerTest` | Pass |
| TC-UC4-28 | With the local list: employee not in the list, wrong PIN, inactive, or a store manager are refused (6c1, 6c3) | – | `SessionHandlerTest` | Pass |
| TC-UC4-29 | The store keeps one Employee object for a cashier who logs in twice | – | `SessionHandlerTest` | Pass |
| TC-UC4-30 | With an accepted login the session opens with cashier, time and opening cash, and is saved locally | FR-47, BR-13, DR-09 | `SessionHandlerTest` | Pass |
| TC-UC4-31 | An opening cash of 0.00 is valid (the drawer can be empty) | – | `SessionHandlerTest` | Pass |
| TC-UC4-32 | A negative or empty amount is rejected and nothing changes; the cashier can enter it again | 8a, FR-47 | `SessionHandlerTest` | Pass |
| TC-UC4-33 | Without an accepted login no session is opened | Contract 18 precondition | `SessionHandlerTest` | Pass |
| TC-UC4-34 | The login is used once: a second opening cash needs a new login | Contract 18 | `SessionHandlerTest` | Pass |
| TC-UC4-35 | A register with an open session does not get a second one | DR-09 | `SessionHandlerTest` | Pass |
| TC-UC4-36 | Closing is refused while a transaction is open; the drawer stays shut | 2a, FR-60 | `SessionHandlerTest` | Pass |
| TC-UC4-37 | With no open transaction the drawer opens for the closing count with the cashier's ID | FR-61, IR-14 | `SessionHandlerTest` | Pass |
| TC-UC4-38 | When the drawer reports an error the cashier still counts | opens it with the key, IR-14 | `SessionHandlerTest` | Pass |
| TC-UC4-39 | Without an open session closeSession does nothing | – | `SessionHandlerTest` | Pass |
| TC-UC4-40 | Expected cash = opening + cash received - cash refunded; the difference is counted - expected | FR-62 | `SessionHandlerTest` | Pass |
| TC-UC4-41 | A negative or empty closing cash is rejected and nothing is recorded | 3a, FR-61 | `SessionHandlerTest` | Pass |
| TC-UC4-42 | Entering the closing cash again replaces the first value | Contract 20 | `SessionHandlerTest` | Pass |
| TC-UC4-43 | Without an open session the closing cash is refused | – | `SessionHandlerTest` | Pass |
| TC-UC4-44 | A difference of 5.00 or less closes the session normally, not to review | 4a, BR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-45 | A difference larger than 5.00 marks the session to review; the cashier gets the warning | 4b, FR-74 | `SessionHandlerTest` | Pass |
| TC-UC4-46 | The session cannot be closed before the closing cash was entered; it stays open | Contract 21 precondition | `SessionHandlerTest` | Pass |
| TC-UC4-47 | Without an open session confirmCloseSession does nothing | – | `SessionHandlerTest` | Pass |
| TC-UC4-48 | After the closing the same register can start a new session (the full cycle of UC4) | – | `SessionHandlerTest` | Pass |
| TC-UC4-49 | The PIN is never written to the log, whatever happens | NFR-08 | `SessionHandlerTest` | Pass |
| TC-UC4-50 | A store manager reviews a session that is to review: the review is recorded with who and why | FR-75 | `ManagerHandlerTest` | Pass |
| TC-UC4-51 | An empty or blank reason is refused before anything else is asked | Contract 29 | `ManagerHandlerTest` | Pass |
| TC-UC4-52 | A cashier, a wrong PIN or an unknown ID are not approved: the store database is not touched | BR-04, NFR-07 | `ManagerHandlerTest` | Pass |
| TC-UC4-53 | The store database is not available when the session is looked up: 409, nothing recorded | AD-05 | `ManagerHandlerTest` | Pass |
| TC-UC4-54 | A session that is not to review (already reviewed, or no difference above the limit): 409 | Contract 29 | `ManagerHandlerTest` | Pass |
| TC-UC4-55 | A review from another register was faster: the write answers NOT_TO_REVIEW and the answer is 409 (DSD) | – | `ManagerHandlerTest` | Pass |
| TC-UC4-56 | The store database goes down between the lookup and the write: 409 | AD-05 | `ManagerHandlerTest` | Pass |
| TC-UC4-57 | The PIN is never given to the store database | NFR-08 | `ManagerHandlerTest` | Pass |
| TC-UC4-58 | No session with this ID in the store database: 404, nothing is recorded | Contract 29 | `ManagerHandlerTest` | Pass |
| TC-UC4-60 | A session with no transaction has no open transaction | – | `CashierSessionTest` | Pass |
| TC-UC4-61 | A transaction that is not complete is open; when it is completed or removed, the session can close | FR-60 | `CashierSessionTest` | Pass |
| TC-UC4-62 | Expected cash = opening cash + cash received - cash refunded, over all transactions | FR-62 | `CashierSessionTest` | Pass |
| TC-UC4-63 | RecordClosingCash stores the amount and gives expected cash and difference | Contract 20 | `CashierSessionTest` | Pass |
| TC-UC4-64 | A closing cash entered before is replaced | Contract 20 | `CashierSessionTest` | Pass |
| TC-UC4-65 | A difference of exactly 5.00 (shortage or surplus) is not reviewed; the limit is "larger than" | BR-17 | `CashierSessionTest` | Pass |
| TC-UC4-66 | A difference larger than 5.00 is to review, a shortage and a surplus alike | BR-17, FR-74 | `CashierSessionTest` | Pass |
| TC-UC4-67 | Closing without the closing count is refused and the session stays open | Contract 21 | `CashierSessionTest` | Pass |
| TC-UC4-68 | An interrupted session ends at the restart, is marked interrupted and has no closing cash | FR-63 | `CashierSessionTest` | Pass |
| TC-UC4-69 | The review clears the flag and records who, when and why | Contract 29 | `CashierSessionTest` | Pass |
| TC-UC4-70 | A session that is not (or no longer) to review refuses a second review and nothing changes | Contract 29 | `CashierSessionTest` | Pass |
| TC-UC4-71 | A session that was never to review cannot be reviewed | – | `CashierSessionTest` | Pass |
| TC-UC4-72 | A store manager with the right PIN is approved and the store knows the manager | BR-04 | `ManagerApprovalTest` | Pass |
| TC-UC4-73 | The Employee object of an already known manager is reused | – | `ManagerApprovalTest` | Pass |
| TC-UC4-74 | A cashier is not a store manager, even with the right PIN | NFR-07 | `ManagerApprovalTest` | Pass |
| TC-UC4-75 | An unknown manager, an inactive one and a wrong PIN are refused | BR-04 | `ManagerApprovalTest` | Pass |
| TC-UC4-76 | HR System not available: the manager is checked with the salted hash of the local list | UC4 6c4, FR-45 | `ManagerApprovalTest` | Pass |
| TC-UC4-77 | With the local list a wrong PIN, a cashier, an inactive manager or an unknown ID are refused | FR-45 | `ManagerApprovalTest` | Pass |
| TC-UC4-78 | The result of a check never contains the PIN | NFR-08 | `ManagerApprovalTest` | Pass |
| TC-UC4-80 | A new register has no open session | – | `RegisterTest` | Pass |
| TC-UC4-81 | OpenSession creates an open session with cashier, start time now and the opening cash | Contract 18 | `RegisterTest` | Pass |
| TC-UC4-82 | A second open session on the same register is refused | DR-09 | `RegisterTest` | Pass |
| TC-UC4-83 | EndSession leaves the register without a session, and a new one can be opened with a new ID | – | `RegisterTest` | Pass |
| TC-UC4-90 | An active cashier is a cashier and not a store manager | – | `EmployeeTest` | Pass |
| TC-UC4-91 | An active store manager is a store manager and not a cashier | – | `EmployeeTest` | Pass |
| TC-UC4-92 | An employee who is not active is neither | UC4 6a: "not an active cashier" | `EmployeeTest` | Pass |
| TC-UC4-93 | An unknown employee is not found (the caller gets null) | – | `StoreTest` | Pass |
| TC-UC4-94 | An employee that was added is found again, and the first one is kept when added twice | – | `StoreTest` | Pass |
| TC-UC4-95 | The correct PIN matches the salted hash | DR-11 | `EmployeeEntryTest` | Pass |
| TC-UC4-96 | A wrong, empty or missing PIN does not match | 6b, 6c3 | `EmployeeEntryTest` | Pass |
| TC-UC4-97 | An entry without hash or salt never matches | – | `EmployeeEntryTest` | Pass |
| TC-UC4-98 | Only an active cashier is an active cashier, only an active store manager an active store manager | – | `EmployeeEntryTest` | Pass |
| TC-UC4-99 | The text of an entry never contains the hash | NFR-08 | `EmployeeEntryTest` | Pass |

#### 5.1.2 Integration and acceptance cases (planned W13 main scenario, W14 extensions)

| Field | Content |
|---|---|
| ID | TC-UC4-100 |
| Title | Main scenario: start-up, login, opening cash, session open |
| Requirements | FR-40, FR-41, FR-42, FR-43, FR-47, FR-49, BR-13 |
| Level | Acceptance |
| Preconditions | Register switched on; catalog and local database available; stubs of the HR System and the Accounting System answering; cashier `E-100` with a known PIN |
| Steps | `POST /api/startup`; `POST /api/sessions` with the cashier and the PIN; `PUT /api/sessions/current/opening-cash` with `"100.00"` (the API takes amounts as strings in currency units) |
| Expected result | Start-up: `200` and the register ID. Login: `201` with the cashier name. Opening cash: `200`, a session open for `E-100` on this register with start time and opening cash 100.00; S-02 shows the name of the cashier and the register ID; the session is in the local database |
| Data | Opening cash 100.00 (`"100.00"`; stored as 10000 cents); PIN only in the test code |
| Status | Partly (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-101 |
| Title | Restart after a crash ends the open session as interrupted |
| Requirements | FR-48, FR-63, UC4 ext. *a |
| Level | Integration |
| Preconditions | A session of this register is open in the local database (simulated crash: the program is stopped without closing it); one sale was open |
| Steps | `POST /api/startup`; then `POST /api/sessions` and the opening cash |
| Expected result | The old session has `end_time` = time of the restart, `is_interrupted` = true and no closing cash; the stored data and the queue are intact; the cashier must log in again; a new session can be opened |
| Data | Old session with opening cash 50.00 |
| Status | Partly (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-102 |
| Title | Accounting System not available at start-up: records stay in the queue, login is shown |
| Requirements | FR-42, IR-07, IR-10, UC4 ext. 3a |
| Level | Integration |
| Preconditions | Three records in the Accounting queue; the Accounting System stub in mode "no answer" |
| Steps | `POST /api/startup` |
| Expected result | `200` and the login screen without waiting; the three records are still in the queue in their original order; the failed attempts are in the log (system, time, error) without personal data |
| Data | Records 1, 2, 3 |
| Status | Not run (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-103 |
| Title | Accounting System does not acknowledge a record: it is kept and sent again later |
| Requirements | FR-42, IR-07, UC4 ext. 3b |
| Level | Integration |
| Preconditions | Two records in the queue; the stub acknowledges the second one only after a retry |
| Steps | `POST /api/startup`; wait for the second sending attempt |
| Expected result | A record leaves the queue only after the acknowledgement; the first record is sent again before the second; sending the same transaction ID twice is accepted by the stub (IR-07) |
| Data | Records 1, 2 |
| Status | Not run (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-104 |
| Title | Login with the local employee list while the HR System is not available |
| Requirements | FR-45, FR-46, IR-09, UC4 ext. 6c |
| Level | Integration |
| Preconditions | HR stub in mode "no answer"; local list updated 3 hours ago with `E-100` |
| Steps | `POST /api/sessions` with the right PIN; again with a wrong PIN; again with an employee that is not in the list |
| Expected result | Right PIN: `201` with a warning that shows the date and time of the last update of the list. Wrong PIN and unknown employee: `403`, nothing changes. The PIN is not in the log |
| Data | List updated 3 hours before the test |
| Status | Not run (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-105 |
| Title | Local employee list older than the maximum age: no offline login |
| Requirements | FR-45, UC4 ext. 6c (Contract 17, E-6) |
| Level | Integration |
| Preconditions | HR stub in mode "no answer"; maximum age 24 hours in the Settings; local list updated 25 hours ago with `E-100` |
| Steps | `POST /api/sessions` with the right PIN |
| Expected result | `403`, the screen shows "HR System not available", no session is opened; with the list updated 23 hours ago the same request gives `201` |
| Data | Maximum age 24 h; ages 25 h and 23 h |
| Status | Not run (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-106 |
| Title | Closing with a difference above 5.00: the session is reviewed by a store manager |
| Requirements | FR-62, FR-74, FR-75, BR-17, NFR-07, UC4 ext. 4b |
| Level | Acceptance |
| Preconditions | Session open with opening cash 100.00 and one cash sale of 20.00; store database available; manager `E-200` with a known PIN |
| Steps | `POST /api/sessions/current/close`; `PUT .../closing-cash` with `"110.00"` (10.00 too little); `POST .../confirm-close`; on the register of the manager: `POST /api/manager/sessions-to-review`; `POST /api/sessions/{id}/review` with a reason; the same review a second time |
| Expected result | Expected cash 120.00 and difference -10.00; confirm-close answers `"toReview": true` (S-03 shows the warning from this field); the session is in the list of the manager; the first review gives `200` and stores reviewer, time and reason in the store database; the second gives `409`; with a cashier PIN the review gives `403` |
| Data | Opening 100.00, cash sale 20.00, counted 110.00 (`"100.00"`, `"110.00"` in the API) |
| Status | Pass (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-107 |
| Title | Closing is refused while a transaction is open |
| Requirements | FR-60, UC4 ext. 2a |
| Level | Acceptance |
| Preconditions | Session open with a sale that is not paid yet |
| Steps | `POST /api/sessions/current/close`; cancel the sale; `POST /api/sessions/current/close` again |
| Expected result | First request `409`, the drawer is not opened, nothing changes. After the cancel: `200` and one drawer opening with the reason "closing count" in the log (IR-14) |
| Data | One sale with one line |
| Status | Pass (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-108 |
| Title | The login screen does not wait for the background jobs |
| Requirements | NFR-02, NFR-19, AD-07 |
| Level | Integration |
| Preconditions | HR, Payment Service and catalog-source stubs answer after 5 s, 10 s and never; two open card authorizations on disk |
| Steps | `POST /api/startup`; measure the time of the answer |
| Expected result | The answer `200` comes before the first stub answers (no job is waited for); the jobs end later without an error; the authorizations are voided or kept for the next start-up (IR-15) |
| Data | Stub delays 5 s, 10 s, none |
| Status | Not run (22 Dec, test report 4.3) |

| Field | Content |
|---|---|
| ID | TC-UC4-109 |
| Title | The PIN is never in the log or in the database |
| Requirements | NFR-08, FR-44, DR-11 |
| Level | Inspection and unit |
| Preconditions | The scenarios of TC-UC4-100, 104 and 106 were run with the PINs of the test employees |
| Steps | Search the log files and the local database for each test PIN; read the code that handles the PIN |
| Expected result | No PIN, in plain text or reversible, is found; the local list holds only the salted hash and the salt; the PIN appears only as a parameter of the checks |
| Data | The PINs of the test employees (test code only) |
| Status | Partly (22 Dec, test report 4.3) |

#### 5.1.3 W14 cases: background jobs, system status, reprints, store manager functions and the routes (levels: unit and integration)

The unit cases are in the test classes of the table (`StoreSyncJobTest`, `AccountingSenderTest`, `SessionHandlerTest`, `ManagerOperationsTest`, `MemorySystemStatusBoardTest`, `AdapterStatusBoardTest`). The routes of `SessionController` and `ManagerController` are tested with the real handlers, the HR System stub and doubles for the storage, through the real HTTP server (`SessionControllerTest`, `ManagerControllerTest`); the real SQLite and PostgreSQL are tested with the handlers (W14 integration cases). Status: Not run until `mvn test` has run with the final code.

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC4-110 | `StoreSyncJob.start` schedules the copy down every 5 minutes and the sending up every minute with a fixed delay, at start-up, and runs nothing itself | FR-42, NFR-02, AD-05 | `StoreSyncJobTest` | Pass |
| TC-UC4-111 | `start` also starts the `AccountingSender` | FR-42 | `StoreSyncJobTest` | Pass |
| TC-UC4-112 | A second `start` does not double the jobs | – | `StoreSyncJobTest` | Pass |
| TC-UC4-113 | Each scheduled task calls its own operation of the store database | AD-05 | `StoreSyncJobTest` | Pass |
| TC-UC4-114 | `NOT_AVAILABLE` is logged as a failed communication and the task ends normally | IR-10 | `StoreSyncJobTest` | Pass |
| TC-UC4-115 | `FAILED` is logged and the task ends normally | IR-10 | `StoreSyncJobTest` | Pass |
| TC-UC4-116 | An exception does not leave the task and is logged without its message | NFR-08 | `StoreSyncJobTest` | Pass |
| TC-UC4-117 | An `Error` is caught too and the next run works | – | `StoreSyncJobTest` | Pass |
| TC-UC4-118 | A log that fails does not stop the task | – | `StoreSyncJobTest` | Pass |
| TC-UC4-119 | A sender that fails to start does not stop the sync jobs | – | `StoreSyncJobTest` | Pass |
| TC-UC4-120 | `shutdown` cancels the jobs and the next run of the sender; a new `start` schedules them again | – | `StoreSyncJobTest` | Pass |
| TC-UC4-121 | The constructor refuses a missing dependency | – | `StoreSyncJobTest` | Pass |
| TC-UC4-122 | Every run reports the store database to the status board: reachable for OK and FAILED, not reachable for NOT_AVAILABLE or an error | NFR-15 | `StoreSyncJobTest` | Pass |
| TC-UC4-130 | `AccountingSender.start` schedules the first run at once with `schedule`, not as a periodic task, and sends nothing itself | FR-42, NFR-02 | `AccountingSenderTest` | Pass |
| TC-UC4-131 | A second `start` does not double the chain of runs | – | `AccountingSenderTest` | Pass |
| TC-UC4-132 | `RECEIVED` deletes the record and the next record goes at once, in order | DR-12, IR-07 | `AccountingSenderTest` | Pass |
| TC-UC4-133 | An empty queue sends nothing and looks again after 5 s | AD-06 | `AccountingSenderTest` | Pass |
| TC-UC4-134 | `NOT_AVAILABLE` keeps the record, adds one attempt, logs it and waits 5 s | IR-07, IR-10 | `AccountingSenderTest` | Pass |
| TC-UC4-135 | The waits after repeated failures are 5 s, 10 s, 30 s, 60 s and then 5 min, repeated | AD-06 | `AccountingSenderTest` | Pass |
| TC-UC4-136 | A record that is finally `RECEIVED` after failures is deleted and the wait starts again for the next one | DR-12 | `AccountingSenderTest` | Pass |
| TC-UC4-137 | `REJECTED` stays first with its reason, is logged and waits like an empty queue (no backoff) | IR-07, AD-06, FR-76 | `AccountingSenderTest` | Pass |
| TC-UC4-138 | A rejected first record is not sent again and blocks the others, run after run | IR-07, AD-06 | `AccountingSenderTest` | Pass |
| TC-UC4-138b | After the store manager resends it (`WAITING`, 0 attempts) the record is sent and deleted and the queue goes on | AD-06, FR-76 | `AccountingSenderTest` | Pass |
| TC-UC4-139 | The wait follows the attempts kept in the queue, so a restart goes on where it stopped | AD-06 | `AccountingSenderTest` | Pass |
| TC-UC4-140 | An exception of the system does not end the chain; only its type is logged | NFR-08 | `AccountingSenderTest` | Pass |
| TC-UC4-141 | An exception of the queue is caught and the waits grow with the errors in a row | – | `AccountingSenderTest` | Pass |
| TC-UC4-142 | `stop` cancels the next run and nothing is scheduled afterwards | – | `AccountingSenderTest` | Pass |
| TC-UC4-143 | An executor that refuses (shut down) ends the chain quietly and is logged | – | `AccountingSenderTest` | Pass |
| TC-UC4-144 | The waiting times and the idle wait can be configured; wrong values are refused | AD-06 | `AccountingSenderTest` | Pass |
| TC-UC4-150 | Before the first call every external system is UNKNOWN with no time | NFR-15 | `SessionHandlerTest` | Pass |
| TC-UC4-151 | The status is the result of the last call of each system, with its time | NFR-15, NFR-18 | `SessionHandlerTest` | Pass |
| TC-UC4-152 | A status older than 5 minutes is UNKNOWN | NFR-15 | `SessionHandlerTest` | Pass |
| TC-UC4-153 | The default tax rate is in use when the Tax Calculator is NOT_AVAILABLE | IR-05, NFR-15 | `SessionHandlerTest` | Pass |
| TC-UC4-154 | The store database shows if it is reachable and the time of the last call that reached it | AD-05 | `SessionHandlerTest` | Pass |
| TC-UC4-155 | The accounting warning is true only when the oldest waiting record is older than the default limit of 1 hour | FR-76 | `SessionHandlerTest` | Pass |
| TC-UC4-156 | A queue that cannot be read gives no warning and the status does not fail | NFR-02 | `SessionHandlerTest` | Pass |
| TC-UC4-157 | The pending refunds come with the kind of their transaction, RETURN or RENTAL_RETURN | FR-77 | `SessionHandlerTest` | Pass |
| TC-UC4-158 | A wrong page (limit 0 or over 100, negative offset) is refused | – | `SessionHandlerTest` | Pass |
| TC-UC4-159 | A saved receipt is printed again and the printer status is the answer, also NO_PAPER | FR-17, IR-13 | `SessionHandlerTest` | Pass |
| TC-UC4-160 | An unknown receipt number is not printed (404) | FR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-161 | The last receipt is printed again; without any receipt there is nothing to print | FR-17 | `SessionHandlerTest` | Pass |
| TC-UC4-162 | The limit of the accounting warning is the setting `accounting_warning_hours` | FR-76 | `SessionHandlerTest` | Pass |
| TC-UC4-163 | The hold of an item that is rented at this register is not removed (the open rentals of the store database are those of the other registers) | AD-05 | `ManagerOperationsTest` | Pass |
| TC-UC4-164 | The refunds refused by the Payment Service are listed with the state NEEDS_APPROVAL and not with PENDING; another state or a wrong page is refused | FR-77 | `SessionHandlerTest` | Pass |
| TC-UC4-170 | The flagged products are the ones below the threshold and the products to check, with the same page | FR-68, FR-19 | `ManagerOperationsTest` | Pass |
| TC-UC4-171 | With the store database down only the local list is returned, and it says so | FR-68 | `ManagerOperationsTest` | Pass |
| TC-UC4-172 | Every operation refuses a cashier, a wrong PIN or an unknown ID and nothing is read or written | BR-04, NFR-07 | `ManagerOperationsTest` | Pass |
| TC-UC4-173 | The operations that need a reason refuse an empty one before the store manager is checked | AD-05, AD-06 | `ManagerOperationsTest` | Pass |
| TC-UC4-174 | The lists of the store database pass their page and the answer; NOT_AVAILABLE is passed on | AD-05, FR-74 | `ManagerOperationsTest` | Pass |
| TC-UC4-175 | A conflict is resolved in the name of the approved store manager and the store answer is passed on | AD-05, QA-16 | `ManagerOperationsTest` | Pass |
| TC-UC4-176 | The corrected first record is sent again in the name of the store manager, with the reason | AD-06, FR-76 | `ManagerOperationsTest` | Pass |
| TC-UC4-177 | A hold is removed with its own transaction; who did it and why go to the log, the PIN never | AD-05, NFR-08 | `ManagerOperationsTest` | Pass |
| TC-UC4-178 | The hold is found also when it is not on the first page of the store database | AD-05 | `ManagerOperationsTest` | Pass |
| TC-UC4-179 | The hold of an item that is rented now is not removed (409); an item without hold or a store that is down change nothing | AD-05 | `ManagerOperationsTest` | Pass |
| TC-UC4-180 | The default tax rate is written to the store database as a fraction, in the name of the store manager | FR-69 | `ManagerOperationsTest` | Pass |
| TC-UC4-181 | A rate below 0 or above 1 (8.25 instead of 0.0825) is refused before anything is checked or written | FR-69 | `ManagerOperationsTest` | Pass |
| TC-UC4-182 | An employee is disabled and enabled in the local list in the name of the store manager | FR-70 | `ManagerOperationsTest` | Pass |
| TC-UC4-183 | The status of the Accounting queue is the one of the queue, with the refused first record | FR-76 | `ManagerOperationsTest` | Pass |
| TC-UC4-184 | A valid catalog file is written to the store database with the number of its products | IR-17 | `ManagerOperationsTest` | Pass |
| TC-UC4-185 | A file with errors, a file that cannot be read, no new file and a store that is down: nothing is written | IR-17 | `ManagerOperationsTest` | Pass |
| TC-UC4-186 | A page that is not valid is refused before the store manager is checked | – | `ManagerOperationsTest` | Pass |
| TC-UC4-190 | The status board keeps the last call and the last success of each system | NFR-15 | `MemorySystemStatusBoardTest` | Pass |
| TC-UC4-191 | A system that never answered has no last success | NFR-15 | `MemorySystemStatusBoardTest` | Pass |
| TC-UC4-192 | The adapters report every call to the board: AVAILABLE when answered, NOT_AVAILABLE when not, and back after the next answer |  NFR-15, AD-07 | `AdapterStatusBoardTest` | Pass |
| TC-UC4-195 | The holds are listed oldest first; an old hold is removed, the hold of a rented item is not (409), a second removal finds no hold | AD-05, QA-16 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-196 | The default tax rate is written to the store database and reaches the register with the next copy of the master data | FR-69, IR-05 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-197 | A wrong PIN, a cashier or a rate that is not a fraction change nothing in the store database | BR-04, NFR-07, FR-69 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-198 | A session is reviewed once; a wrong session ID is not found (404), an empty reason or a wrong PIN write nothing (Contract 29, issue #73) | FR-74, AD-05 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-199 | The catalog file is imported once; stock and the RENTED status are kept; a second import is NO_NEW_FILE | IR-17 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-200 | With the store database down the operations answer not available and change nothing | AD-05 | `ManagerHandlerWithStoreTest` (PostgreSQL) | Pass |
| TC-UC4-201 | The rental return that closes a rental conflict is saved at the register of the store manager with its Accounting record (type `RETURN`, the amounts of the rental); the rows do not go up again | AD-05, AD-06, IR-06 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC4-202 | When the register cannot save the Accounting record, nothing is saved in the store database and the conflict stays open | DR-13, IR-07 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC4-203 | A rental that was returned meanwhile is not refunded: only the conflict is marked as resolved | AD-05 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC4-204 | A rental with two conflicts is closed and refunded once; the second conflict can still be resolved | AD-05 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC4-205 | The register of the closed rental finds the rental that keeps the item after the next copy of the master data | AD-05, QA-16 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC4-206 | A card refund approved by the Payment Service becomes `CARD_REFUNDED` with its reference | IR-03, FR-55 | `RentalConflictRefundTest` | Pass |
| TC-UC4-207 | Payment Service without answer: the status is asked once with the same transaction ID | IR-02, AD-07 | `RentalConflictRefundTest` | Pass |
| TC-UC4-208 | An unknown or refused card refund stays `PENDING` and the conflict is resolved | FR-55, FR-77 | `RentalConflictRefundTest` | Pass |
| TC-UC4-209 | The Payment Service is not called for a cash rental or for a conflict that was not resolved | FR-55 | `RentalConflictRefundTest` | Pass |
| TC-UC4-210 | Two registers rent the same kayak: the store manager resolves the conflict, the card is refunded and the result reaches the store database | AD-05, QA-16, IR-03 | `RentalConflictFlowTest` (PostgreSQL) | Pass |
| TC-UC4-211 | The same with the Payment Service down: the refund is in the pending refunds of the register | FR-77 | `RentalConflictFlowTest` (PostgreSQL) | Pass |
| TC-UC4-212 | A refused card refund is listed with NEEDS_APPROVAL until it is paid in cash; it is not listed with PENDING | FR-77 | `SqliteTransactionRepositoryTest` | Pass |

| ID | Title and expected result (system API, level: integration) | Requirements | Status |
|---|---|---|---|
| TC-API-40 | Main scenario through the API: login 201, opening cash 200, close 200, closing cash gives expected cash and difference, confirm gives `toReview` true for 7.50 | FR-40, FR-47, FR-60 to FR-62, BR-17, Contracts 17 to 21 | Pass |
| TC-API-41 | Wrong PIN, a store manager and an unknown ID are refused with the same 403; the PIN is not in the answer | FR-43, FR-44, NFR-07 | Pass |
| TC-API-42 | HR System down and no local list: 503 HR System not available; a missing PIN is 400 | FR-45, UC4 6c | Pass |
| TC-API-43 | Opening cash: 409 before the login, 400 negative or not an amount, 200 zero, 409 when a session is open | FR-47, UC4 8a, DR-09 | Pass |
| TC-API-44 | Closing without a session and confirming before the count are 409; a negative closing cash is 400 | FR-60 to FR-62 | Pass |
| TC-API-45 | `POST /api/startup` gives the result of the start-up; a failed start-up is 503 | FR-41, UC4 2a | Pass |
| TC-API-46 | `GET /api/status`: each system with its state, the tax default, the accounting warning and the store database | NFR-15, FR-76 | Pass |
| TC-API-47 | `GET /api/refunds`: the pending refunds and, with `status=NEEDS_APPROVAL`, the refused ones, with `kind` (`RETURN` or `RENTAL_RETURN`), `id`, `status`, amount and date; another status or limit 0 is 400 | FR-77 | Pass |
| TC-API-48 | Reprint of the last receipt and of a receipt by number: the printer status is a 200; no receipt is 404 | FR-17, IR-13 | Pass |
| TC-API-60 | A request without manager, with a cashier or with a wrong PIN is 403 on every manager route and nothing changes | BR-04, FR-06, NFR-07 | Pass |
| TC-API-61 | Flagged products: both lists; without the store database only the first, with `stockCheckAvailable` false; limit 500 is 400 | FR-68 | Pass |
| TC-API-62 | Lists of the store database: `items` and `hasMore` with the page of the request; 409 when the store is down | AD-05, FR-74 | Pass |
| TC-API-63 | Resolve a conflict: 400 without reason, 200, 409 when there is no open conflict or the store is down | AD-05, QA-16 | Pass |
| TC-API-64 | Resend the refused record: 200; a record that is not the refused first one is 409 | AD-06, FR-76 | Pass |
| TC-API-65 | Remove a hold: 200; 404 when the item has no hold; 409 when it is rented | AD-05 | Pass |
| TC-API-66 | Default tax rate: 200; 8.25 or abc or a missing rate is 400; store down is 409 | FR-69, IR-05 | Pass |
| TC-API-67 | `active` false disables and true enables the employee in the local list; another value is 400 | FR-70 | Pass |
| TC-API-68 | Review of a session: 200, 400 without reason, 404 unknown, 409 not to review or store down, 403 for a cashier | FR-75, Contract 29 | Pass |
| TC-API-69 | Catalog import: 200 with the status, 422 with the wrong fields, 409 for a file or a store that is not available, 400 without file | IR-17 | Pass |
| TC-API-70 | Status of the Accounting queue with the refused first record and its reason | FR-76, AD-06 | Pass |

### 5.2 Test cases of UC1 Process Sale (Alfonso)

Owner: Alfonso. The unit cases below are in the tests of the W13 code (the case number is in the comment above the test method). They use fakes for the repositories, the external systems and the devices (DC-01). Contracts 1 to 4 and 31 to 33 and the extensions 4a, 6a, 7a, 9b1a, 9b2a, 9b2b and 11c are covered. The integration and acceptance cases (AC-01 to AC-05 of SRS §4.1) are planned for W14 with the simulators.

#### 5.2.1 Unit cases (level: unit)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC1-01 | A new sale is not complete, has no lines and a subtotal of 0 | Contract 1, FR-01 | `SaleTest` | Pass |
| TC-UC1-02 | Each line has the price of the product; the running subtotal is the sum of the lines | Contract 2, FR-02, FR-03 | `SaleTest` | Pass |
| TC-UC1-03 | A removed line is gone and the subtotal is updated; the other lines keep their number | Contract 32, FR-05 | `SaleTest` | Pass |
| TC-UC1-04 | A price approved by a store manager changes the line and its subtotal, not the product; a negative price is refused | Contract 31, FR-06, BR-04 | `SaleTest` | Pass |
| TC-UC1-05 | The tax request has one line per sale line, in order, with item ID, quantity and subtotal | IR-04 | `SaleTest` | Pass |
| TC-UC1-06 | The tax of the Tax Calculator is set per line; total = subtotal + tax; the sale is complete | Contract 3, FR-08 | `SaleTest` | Pass |
| TC-UC1-07 | 7a: the default tax rate is used per line, rounded half up, and the sale and its Accounting record are marked *tax to be corrected* | IR-05, data model §6 | `SaleTest` | Pass |
| TC-UC1-08 | A sale can be paid only when complete and not paid; cash at least the total, card and check exactly the total | Contract 4, BR-18 | `SaleTest` | Pass |
| TC-UC1-09 | After the payment the sale is paid, a second payment is refused, the stock goes down (also below zero) and the receipt and the Accounting record have the data of the sale | FR-13, FR-14, FR-19, FR-71, IR-06 | `SaleTest` | Pass |
| TC-UC1-10 | Cash: payment of the total, change due, the drawer opens for the cashier; a jammed drawer does not stop the payment | FR-10, IR-14 | `PaymentMethodsTest` | Pass |
| TC-UC1-11 | Card approved: the token goes only to the Payment Service, the open authorization is kept, only the last 4 digits are kept | FR-11, IR-01, IR-15, DC-06 | `PaymentMethodsTest` | Pass |
| TC-UC1-12 | 9b1a: the card cannot be read: no call to the Payment Service, no payment, nothing to void | IR-12 | `PaymentMethodsTest` | Pass |
| TC-UC1-13 | 9b2a: card declined: no payment, nothing to void | FR-11 | `PaymentMethodsTest` | Pass |
| TC-UC1-14 | 9b2b: no answer: the retry uses the same transaction ID; giving up the card voids the authorization | IR-02, IR-15, AD-07 | `PaymentMethodsTest` | Pass |
| TC-UC1-15 | Main success scenario with cash: new sale, item, end, payment; the sale is saved with its Accounting record, the receipt is printed and the stock goes down | AC-01, FR-01 to FR-16 | `SaleHandlerTest` | Pass |
| TC-UC1-16 | Card payment approved: last 4 digits and authorization code on the answer, the receipt and the Accounting record | FR-11, FR-71 | `SaleHandlerTest` | Pass |
| TC-UC1-17 | 4a: unknown item: nothing is added; a quantity of 0 is refused | FR-03, FR-18 | `SaleHandlerTest` | Pass |
| TC-UC1-18 | 11c: the stock level falls below zero: warning, the sale goes on | FR-19 | `SaleHandlerTest` | Pass |
| TC-UC1-19 | 6a: end without lines is refused; 7a: Tax Calculator not available, default rate and the mark | FR-08, IR-05 | `SaleHandlerTest` | Pass |
| TC-UC1-20 | Payment refused when the sale is not ended or the cash is lower than the total; nothing is saved | BR-18 | `SaleHandlerTest` | Pass |
| TC-UC1-21 | 9b2b: card not available, then cash: the card authorization is voided before the cash payment | AD-07, IR-15 | `SaleHandlerTest` | Pass |
| TC-UC1-22 | A line is removed; a new price needs a store manager with the right PIN | FR-05, FR-06, BR-04 | `SaleHandlerTest` | Pass |
| TC-UC1-23 | Cancel a sale that is not paid: no stock change, nothing saved | Contract 33, FR-07 | `SaleHandlerTest` | Pass |
| TC-UC1-24 | One sale at a time: a sale left without paying it is cancelled when the next one starts (defect D-9) | Contracts 1 and 33, FR-07 | `SaleHandlerTest` | Pass |

### 5.3 Test cases of UC2 Handle Returns (Yasmine)

Owner: Yasmine. The unit cases below are in the tests of the W13 code (the case number is in the comment above the test method). They use fakes for the repositories, the store database, the cash drawer and the printer (DC-01), and the real `Sale` of UC1 for the domain tests. Contracts 5, 6, 7, 8 (cash refund), 9 (approval of a cash refund), 36 and 37, the status check of a pending card refund (Contract 30, extension 9b2b) and the extensions 4a, 5a, 6a, 9b2a and 9c are covered, and the routes of `ReturnController` (section 5.3.2). The card refund (`CreditCardPaymentMethod.refund`, Contract 8 with a card, extensions 9b2a and 9b2b) is covered by TC-UC2-47 to TC-UC2-50; the acceptance case with the simulators is TC-UC2-51 (section 5.3.2).

#### 5.3.1 Unit cases (level: unit)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC2-01 | The refund of a return line is the value given by the sale line (price and tax of the sale) | FR-23 | `ReturnLineItemTest` | Pass |
| TC-UC2-02 | A damaged item is refunded in the same way; only the stock differs | FR-23 | `ReturnLineItemTest` | Pass |
| TC-UC2-03 | `RESELLABLE` and `UNDAMAGED` are resellable; `DAMAGED` is not | FR-23 | `ReturnLineItemTest` | Pass |
| TC-UC2-04 | The quantity of a return line must be a whole number larger than 0 | FR-22 | `ReturnLineItemTest` | Pass |
| TC-UC2-05 | The quantity already returned of a line is known; 0 for a line never returned | FR-21 | `QuantitiesResultTest` | Pass |
| TC-UC2-06 | The store database does not answer: no quantity is known (NOT_AVAILABLE) | FR-21, review #70 E-2 | `QuantitiesResultTest` | Pass |
| TC-UC2-07 | `findSale` shows the quantity left to return of each line | FR-21 | `ReturnResultsTest` | Pass |
| TC-UC2-08 | No sale, sale too old or sale not available: no lines and no tender | FR-21, BR-07 | `ReturnResultsTest` | Pass |
| TC-UC2-09 | An added return line gives the refund value, the refund total and the tender of the sale | FR-22 | `ReturnResultsTest` | Pass |
| TC-UC2-10 | 6a: an item not in the sale, or too large a quantity, adds no line | FR-22 | `ReturnResultsTest` | Pass |
| TC-UC2-11 | Contract 5: a new return has the next transaction ID, belongs to the open session and is not complete | FR-20, Contract 5 | `ReturnHandlerTest` | Pass |
| TC-UC2-12 | Contract 36: a return that is not confirmed is removed from the session; stock and sale do not change | FR-24, Contract 36 | `ReturnHandlerTest` | Pass |
| TC-UC2-13 | Nothing to cancel when no return is active | FR-24 | `ReturnHandlerTest` | Pass |
| TC-UC2-14 | A sale of today and a sale of 30 days ago can be returned | BR-07 | `SaleRefundPeriodTest` | Pass |
| TC-UC2-15 | 5a: a sale of 31 days ago is older than the refund period | BR-07 | `SaleRefundPeriodTest` | Pass |
| TC-UC2-16 | A new return is not complete and has a refund total of 0 | Contract 5 | `ReturnTest` | Pass |
| TC-UC2-17 | A line is refunded at the price and tax of the sale; the refund total is the sum of the lines | FR-22, FR-23 | `ReturnTest` | Pass |
| TC-UC2-18 | 6a: an item that is not in the sale is refused | FR-22 | `ReturnTest` | Pass |
| TC-UC2-19 | 6a: the quantity cannot be larger than bought minus already returned minus already entered | FR-22 | `ReturnTest` | Pass |
| TC-UC2-20 | A sale line that was returned in full cannot be returned again (no refund twice) | FR-22, BR-07 | `ReturnTest` | Pass |
| TC-UC2-21 | Contract 37: a removed line gives the new refund total and its quantity can be entered again | FR-22, Contract 37 | `ReturnTest` | Pass |
| TC-UC2-22 | No line can be added before the sale is found | Contract 6 | `ReturnTest` | Pass |
| TC-UC2-23 | Contract 6: the sale of this register is read locally; the quantity already returned is the larger of this register and the other registers | FR-21, Contract 6 | `ReturnHandlerTest` | Pass |
| TC-UC2-24 | The sale of another register is asked to the store database | FR-21 | `ReturnHandlerTest` | Pass |
| TC-UC2-25 | 4a: no sale with this receipt number | FR-21 | `ReturnHandlerTest` | Pass |
| TC-UC2-26 | The sale is at another register and the store database does not answer: the return is refused (SALE_NOT_AVAILABLE) | FR-21, review #70 E-2 | `ReturnHandlerTest` | Pass |
| TC-UC2-27 | The quantities returned at the other registers are not known: the return is refused and no line can be entered | FR-21, review #70 E-2 | `ReturnHandlerTest` | Pass |
| TC-UC2-28 | 5a: a sale older than 30 days is refused | BR-07 | `ReturnHandlerTest` | Pass |
| TC-UC2-29 | Contract 7: a return line gives its refund value and the refund total | FR-22, FR-23, Contract 7 | `ReturnHandlerTest` | Pass |
| TC-UC2-30 | 6a: an item not in the sale or too many items add no line; the quantity left is given | FR-22, Contract 7 | `ReturnHandlerTest` | Pass |
| TC-UC2-31 | Contract 37: removing a line gives the new refund total | FR-22, Contract 37 | `ReturnHandlerTest` | Pass |
| TC-UC2-32 | A refund keeps its amount, tender, state and reference | FR-25, FR-26 | `RefundTest` | Pass |
| TC-UC2-33 | The state of a pending card refund changes when the Payment Service answers | FR-77 | `RefundTest` | Pass |
| TC-UC2-34 | Only a failed card refund or a check needs a store manager; the other outcomes can be saved | FR-25 | `RefundTest` | Pass |
| TC-UC2-35 | A cash refund opens the drawer for the employee with the reason `CASH_REFUND`; a drawer that does not open does not stop the refund | FR-25, IR-14 | `CashRefundTest` | Pass |
| TC-UC2-36 | Main success scenario with a cash sale: the refund is paid in cash, the return is saved once with its Accounting record, the stock goes back for the resellable item only, the receipt is printed | FR-20 to FR-29, Contract 8 | `ReturnHandlerTest` | Pass |
| TC-UC2-37 | A printer that fails does not undo the return | FR-29, IR-13 | `ReturnHandlerTest` | Pass |
| TC-UC2-38 | A return without a line cannot be confirmed | FR-22, Contract 8 | `ReturnHandlerTest` | Pass |
| TC-UC2-39 | A refund that needs a store manager pays nothing and saves nothing; the stock does not change | FR-25, Contract 8 | `ReturnHandlerTest` | Pass |
| TC-UC2-40 | 9b2a: a card refund that was declined waits for a store manager; the manager approves the cash refund before the save: the return is saved once with the approval in its `CASH_PAID` refund, the drawer opens for the cashier, the stock goes back, the receipt is printed; an approval before the confirmation is refused | FR-25, FR-29, Contract 9 | `ReturnHandlerTest` | Pass |
| TC-UC2-41 | A wrong PIN gives `NOT_APPROVED`, a blank reason is refused: no cash, nothing saved, the refund still waits | FR-25, Contract 9 | `ReturnHandlerTest` | Pass |
| TC-UC2-42 | 9b2b: a card refund saved as `PENDING` stays `PENDING` while the Payment Service says `PROCESSING`; an `APPROVED` answer adds a `CARD_REFUNDED` row with the payment reference | FR-26, FR-77, Contract 30 | `ReturnHandlerTest` | Pass |
| TC-UC2-43 | 9b2b then 9b2a: the pending refund is `DECLINED` and becomes `NEEDS_APPROVAL`; the manager approves the cash refund of the saved return: only a `CASH_PAID` row with the manager and the reason is added, nothing is saved again | FR-25, FR-77, Contract 9 | `ReturnHandlerTest` | Pass |
| TC-UC2-44 | An answer that is not known (`NOT_AVAILABLE`) never leads to cash: the refund stays `PENDING` and nothing is written | FR-26, FR-77 | `ReturnHandlerTest` | Pass |
| TC-UC2-45 | A status check or an approval of a return without a saved refund, or of a refund that does not wait for approval, is refused (409); a refund that is already final is answered as it is | FR-25, FR-77 | `ReturnHandlerTest` | Pass |
| TC-UC2-46 | 9c: the sale was paid by check: the refund needs a store manager and the Payment Service is not called | FR-25 | `PaymentMethodsTest` | Pass |
| TC-UC2-47 | Card refund approved: the Payment Service gets the transaction ID of the return and the payment reference of the sale, never the card number; the state is `CARD_REFUNDED` with the reference and no status check is needed | FR-26, IR-03, NFR-11 | `PaymentMethodsTest` | Pass |
| TC-UC2-48 | 9b2a: card refund declined (confirmed failure): `NEEDS_APPROVAL` with the reason, nothing is paid or saved | FR-25, FR-26 | `PaymentMethodsTest` | Pass |
| TC-UC2-49 | 9b2b: no answer: the status is asked once with the same transaction ID; `APPROVED` gives `CARD_REFUNDED`, a confirmed failure gives `NEEDS_APPROVAL`, `PROCESSING` or no answer gives `PENDING` (saved, nothing paid) | FR-26, FR-77 | `PaymentMethodsTest` | Pass |
| TC-UC2-50 | A retry of the same return sends the same refund request (same transaction ID, same payment reference), so the Payment Service never refunds twice (IR-02); a payment that is not a card payment is refused | FR-26, IR-02 | `PaymentMethodsTest` | Pass |
| TC-UC2-52 | Pending refund mode (§3.8): the saved refund of a return is read with its current state; an unknown ID or a rental return has none | FR-77, FR-26 | `ReturnHandlerTest` | Pass |
| TC-UC2-53 | FR-29: the receipt of a return shows the receipt number of the original sale; the receipt of a sale has none; the printed receipt and the reprint read from the database show it too | FR-29, FR-71 | `ReturnTest`, `ReturnHandlerTest`, `SqliteTransactionRepositoryTest` | Pass |
| TC-UC2-54 | A return left without confirming it is cancelled when the next one starts, so the session can be closed (defect D-9) | Contracts 5 and 36, FR-24 | `ReturnHandlerTest` | Pass |

#### 5.3.2 System API cases (level: integration)

The routes of `ReturnController` are tested with the real `ReturnHandler`, the local SQLite database with the test data (sale R01-000001 paid in cash) and the real HTTP server (`ReturnControllerTest`).

| ID | Title and expected result | Requirements | Status |
|---|---|---|---|
| TC-API-30 | Main scenario through the API: `POST /api/returns` answers 201; an unknown receipt is 404; an item not in the sale or too large a quantity is 409; a wrong condition is 400; a removed line gives refund total 0.00; confirming without a line is 409; the confirmation answers `CASH_PAID` with the receipt number; `GET …/refund` then answers `CASH_PAID` and `CASH` | FR-20 to FR-23, FR-25, FR-29, Contracts 5 to 8, 37 | Pass |
| TC-API-31 | `DELETE /api/returns/{id}` answers 204 and a second call is 404; a return that is not in progress is 404 | FR-24, Contract 36 | Pass |
| TC-API-32 | `GET …/refund` of a return without a saved refund is 404; `POST …/refund-status` and `POST …/cash-approval` of a return without a saved refund are 409; a cash approval without a reason is 400 | FR-25, FR-77, Contracts 9 and 30 | Pass |
| TC-UC2-51 | Acceptance: a sale of the tent is made with the routes of `SaleController` and returned with the routes of `ReturnController`, once paid in cash and once by card, on the same session and database, with the simulators (real `CashPaymentMethod`, `CreditCardPaymentMethod`, `CardReaderDriver`, `PaymentServiceStub`); cash: `CASH_PAID`; card: `CARD_REFUNDED` and the stub has approved the refund of the return; in both, the refund is the total of the sale and the receipt shows the receipt number of the sale (`ReturnAcceptanceTest`) | FR-20 to FR-26, FR-29 | Pass |

### 5.4 Test cases of UC5 Return Rental (Alfonso)

Owner: Alfonso (UC5 was designed by Haifa, who reviews the code in W14). The unit cases below are in the tests of the W13 code (the case number is in the comment above the test method), with fakes for the repositories, the external systems and the devices (DC-01). The main success scenario (contracts 22, 23, 26, 28) and the extensions 5a, 6a (contract 27), 7a1 and the cancel (contract 35) are covered. The W14 cases (TC-UC5-16 to TC-UC5-26) cover 5b (contracts 24 and 25), the 7b payment (contract 4), 9b2a, 9b2b and 9c (contracts 9 and 30); section 5.4.2 has the cases with the real database and through the system API.

#### 5.4.1 Unit cases (level: unit)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC5-01 | A new rental return is not complete | Contract 22 | `RentalReturnTest` | Pass |
| TC-UC5-02 | The rental line found shows the rental, customer, item, rental date, due date, deposit and tender; a second line is refused | Contract 23, FR-51 | `RentalReturnTest` | Pass |
| TC-UC5-03 | The open line of a rental by serial number or receipt number; SEVERAL when more items are out, NONE when the line is closed | Contract 23, FR-51, 5a | `RentalReturnTest` | Pass |
| TC-UC5-04 | Returned on time: no late fee, the whole deposit is refunded | Contract 26, FR-54, BR-10 | `RentalReturnTest` | Pass |
| TC-UC5-05 | Returned 2 days late: late fee = days x fee per day, its tax from the Tax Calculator, both kept from the deposit | BR-16, BR-10, FR-53 | `RentalReturnTest` | Pass |
| TC-UC5-06 | Late fee and tax above the deposit: no refund, the difference is still due (7b); default tax rate and the mark (7a1); no completion before it is paid | 7a1, 7b, IR-05 | `RentalReturnTest` | Pass |
| TC-UC5-07 | A damaged item needs a note; after the store manager confirms it the whole deposit is kept and the item goes to maintenance | 6a, FR-52, BR-10 | `RentalReturnTest` | Pass |
| TC-UC5-08 | Completion: the line and the rental are closed, the item is available, the cash refund is counted for the drawer | Contract 28, FR-55, FR-57 | `RentalReturnTest` | Pass |
| TC-UC5-09 | A rental with another item still out stays open; a PENDING card refund closes it as *Closed, refund pending* | Contract 28, FR-77 | `RentalReturnTest` | Pass |
| TC-UC5-10 | Main success scenario: rental found by serial number, 2 days late, cash refund of the rest of the deposit, saved with its Accounting record, receipt printed, item available, rental closed, expected cash of the session reduced | UC5 steps 1-11, FR-50 to FR-59, IR-06, IR-14 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-11 | A rental of another register is found through the store database; a rental is also found by its receipt number | FR-51, AD-05, Contract 23 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-12 | 5a no open rental for the code; store database not available (409); several items out (scan the item) | 5a, AD-05 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-13 | 7a1 Tax Calculator not available: default rate and the mark; 7b amount still due blocks the confirmation until it is paid | 7a1, 7b, IR-05 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-14 | 6a damaged item: pending until a store manager with the right PIN confirms it; then no refund and the item under maintenance | 6a, FR-52, BR-04 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-15 | Cancel a rental return that is not confirmed: the rental, its line and the item do not change; nothing is saved | Contract 35, FR-56 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-16 | 7b the customer pays the amount still due in cash; then the rental return is saved without a refund | 7b, FR-73, Contract 4 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-17 | 7b no payment before the condition is recorded, nor when nothing is still due (409) | 7b, FR-73 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-18 | 5b no receipt and no readable serial number: the open rentals of the customer are listed and one is selected | 5b, FR-51, Contracts 24 and 25 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-19 | 5b a rental with two items still out needs the serial number; with the store database down only the rentals of this register are listed | 5b, AD-05 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-20 | 5b only an open rental of the list of the customer can be selected | 5b, Contracts 24 and 25 | `RentalReturnTest` | Pass |
| TC-UC5-21 | 7b the amount still due is paid before the rental return is complete, exactly for a card or a check | 7b, FR-73 | `RentalReturnTest` | Pass |
| TC-UC5-22 | 9c rental paid by check: no refund at the confirmation; a store manager approves the cash refund | 9c, FR-55, Contract 9 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-23 | 9b2b a card refund saved as `PENDING`: still processing, then `CARD_REFUNDED` | 9b2b, FR-55, FR-77, Contract 30 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-24 | 9b2b then 9b2a: the pending card refund failed; the store manager approves the cash refund | 9b2a, FR-55, Contract 9 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-25 | Contract 9: a refund that waits for approval becomes `CASH_PAID` with the store manager and the reason | FR-55, Contract 9 | `RefundTest` | Pass |
| TC-UC5-26 | 5b the customer also has a rental made at another register: it is listed and can be selected | 5b, AD-05 | `RentalReturnHandlerTest` | Pass |
| TC-UC5-33 | A rental return left without confirming it is cancelled when the next one starts, which finds the same rental; when its amount due is already paid it is 409 (defect D-9) | Contracts 22 and 35, FR-56 | `RentalReturnHandlerTest` | Pass |

#### 5.4.2 Cases with the database and through the system API (level: integration)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC5-27 | 11a the receipt of a rental return is printed again, by its number and as the last receipt, with the deposit, the late fee and the refund | 11a, FR-59, NFR-11 | `SqliteTransactionRepositoryTest` | Pass |
| TC-UC5-28 | A rental returned at another register is closed in the local database too, so it cannot be returned twice; a second copy changes nothing | FR-57, AD-05 | `JdbcStoreDatabaseSyncTest` (PostgreSQL) | Pass |
| TC-UC5-29 | UC3 then UC5: the rented kayak comes back undamaged, the deposit is refunded, the item is available and the rental is closed | FR-54, FR-55, FR-57 | `HandlersWithSqliteTest` | Pass |
| TC-UC5-30 | UC3 then UC5 with a damaged kayak: a wrong PIN is refused, the store manager confirms and the item is under maintenance | 6a, FR-52, FR-57, FR-72 | `HandlersWithSqliteTest` | Pass |
| TC-UC5-31 | The open rental of the test data is found by its customer and returned | 5b, FR-51 | `HandlersWithSqliteTest` | Pass |
| TC-UC5-32 | The item is on hold in the store database during the rental, and available without a hold when the return is sent | AD-05, FR-57 | `RegisterToStoreFlowTest` (PostgreSQL) | Pass |
| TC-API-10 | 5b and 7b through the API: list of the open rentals, late fee above the deposit, payment of the amount still due, confirmation | 5b, 7b, FR-51, FR-73 | `RentalReturnControllerTest` | Pass |
| TC-API-11 | Found by serial number; 409 when the rentals of a customer are asked and the store database is down | FR-51, AD-05 | `RentalReturnControllerTest` | Pass |
| TC-API-12 | A damaged item needs a store manager (403 with a wrong PIN); the whole deposit is kept | 6a, FR-52, FR-72 | `RentalReturnControllerTest` | Pass |
| TC-API-13 | Refund status and cash approval of a rental return without a saved refund are 409; without a store manager 403 | FR-55, FR-77 | `RentalReturnControllerTest` | Pass |

#### 5.4.3 Acceptance case on the screens

| ID | Title and expected result | Requirements | How | Status |
|---|---|---|---|---|
| TC-UC5-34 | UC5 on the screens S-08, S-05, S-09 and S-06 with the demo data: returned late (7a), 5a, 5b, damaged (6a), cancel (8a), card, check with the approval of a store manager (9c), amount still due (7b), reprint (11a) and S-09 left without finishing. The amounts, the status of the item and the records of the store database are right | FR-50 to FR-59, FR-72, FR-73 | In the browser, with and without PostgreSQL (test report §4.4) | Pass |

### 5.5 Test cases of UC3 Process Rental (Avni)

Owner: Avni. The unit cases below are in the tests of the UC3 code (the case number is in the comment above the test method). They use fakes for the repositories, the store database, the Tax Calculator and the devices (DC-01). Contracts 10 to 15, the rental payment (Contract 4) and the cancel are covered, with the extensions 4a, 4a.3, 5a, 7a, 7b, 8a, 11a (Tax Calculator not available) and 13b (card declined or no answer). The domain classes are tested on their own (TC-UC3-01 to TC-UC3-21), `RentalHandler` with fakes (TC-UC3-22 to TC-UC3-49).

#### 5.5.1 Unit cases (level: unit)

| ID | Title and expected result | Requirements | Test class | Status |
|---|---|---|---|---|
| TC-UC3-01 | Rental fee = fee per day x days, due date = rental date + days, the deposit of the product | Contract 14, FR-34 | `RentalLineItemTest` | Pass |
| TC-UC3-02 | Only 1, 3 or 7 days are accepted; 0, 2, 5, 14 and -1 days are refused | BR-15 | `RentalLineItemTest` | Pass |
| TC-UC3-03 | A refused period keeps the period, fee and due date chosen before | BR-15 | `RentalLineItemTest` | Pass |
| TC-UC3-04 | 8a: another period replaces the fee and the due date | Contract 14, FR-34 | `RentalLineItemTest` | Pass |
| TC-UC3-05 | A line is overdue only when it is open and its due date is before today | FR-31, BR-12 | `RentalLineItemTest` | Pass |
| TC-UC3-06 | A line is added for the item; the rental knows which items it has | Contract 13, FR-32 | `RentalTest` | Pass |
| TC-UC3-07 | Each line knows its rental and its number from 1 (kept in rental_line and rental_return_line) | DR-07 | `RentalTest` | Pass |
| TC-UC3-08 | The period is set on the line of the line number | Contract 14 | `RentalTest` | Pass |
| TC-UC3-09 | A wrong line number or period gives invalid terms | BR-15 | `RentalTest` | Pass |
| TC-UC3-10 | The rental has an overdue line only after the due date | FR-31, BR-12 | `RentalTest` | Pass |
| TC-UC3-11 | The tax request has the rental fee of each line, not the deposit | BR-10, IR-04 | `RentalTest` | Pass |
| TC-UC3-12 | Total = fee + tax of the Tax Calculator + deposit; the rental is complete | Contract 15, FR-35, BR-10 | `RentalTest` | Pass |
| TC-UC3-13 | Default tax rate on the fee only; the rental is marked tax to be corrected | IR-05, BR-10 | `RentalTest` | Pass |
| TC-UC3-14 | A rental without lines, or with a line without period, cannot be ended | Contract 15 | `RentalTest` | Pass |
| TC-UC3-15 | A new rental has its ID as receipt number, its date, a subtotal of 0 and is not complete or paid | Contract 10, FR-30 | `RentalTest` | Pass |
| TC-UC3-16 | After the payment every item of the rental is Rented | FR-38, BR-11 | `RentalTest` | Pass |
| TC-UC3-17 | Two customers with the same ID are the same customer | FR-31 | `CustomerTest` | Pass |
| TC-UC3-18 | A customer cannot be created without an ID | FR-31, DR-18 | `CustomerTest` | Pass |
| TC-UC3-19 | The rental data of a rentable product: name, fee per day, deposit | FR-32 | `ItemAndProductDescriptionTest` | Pass |
| TC-UC3-20 | A product that is not rentable has no rental data | FR-32 | `ItemAndProductDescriptionTest` | Pass |
| TC-UC3-21 | markRented changes the status of the item to Rented | FR-38, BR-11 | `ItemAndProductDescriptionTest` | Pass |
| TC-UC3-22 | Cash payment: change due, the item is Rented, the rental and its Accounting record are saved, the receipt shows the serial number, period, due date and the deposit apart | Contract 4, FR-37, FR-38, FR-39 | `RentalHandlerTest` | Pass |
| TC-UC3-23 | Payment refused before the end and for a cash amount lower than the total; nothing is saved | FR-37, BR-18 | `RentalHandlerTest` | Pass |
| TC-UC3-24 | Card declined: the rental stays open, nothing is saved, cash can be used | FR-66 | `RentalHandlerTest` | Pass |
| TC-UC3-25 | Card without an answer, then cash: the card is voided first | FR-66, IR-15, AD-07 | `RentalHandlerTest` | Pass |
| TC-UC3-26 | Cancel after a card without an answer: the card is voided and the hold removed | FR-36, IR-15 | `RentalHandlerTest` | Pass |
| TC-UC3-27 | The rental in progress is known until it is paid | Contract 10 | `RentalHandlerTest` | Pass |
| TC-UC3-28 | Only one rental at a time: a rental left without paying it is cancelled when the next one starts (defect D-9) | Contract 10 | `RentalHandlerTest` | Pass |
| TC-UC3-29 | No rental outside an open cashier session | Contract 10, FR-30 | `RentalHandlerTest` | Pass |
| TC-UC3-30 | The operations need a rental in progress | Contracts 11 to 15 | `RentalHandlerTest` | Pass |
| TC-UC3-31 | A customer of the local copy is accepted | Contract 11, FR-31 | `RentalHandlerTest` | Pass |
| TC-UC3-32 | A customer of another register is found in the store database | Contract 11, FR-31 | `RentalHandlerTest` | Pass |
| TC-UC3-33 | 4a: unknown customer, also when the store database is not available | FR-31 | `RentalHandlerTest` | Pass |
| TC-UC3-34 | 5a: a customer with an overdue rental cannot rent | FR-31, BR-12 | `RentalHandlerTest` | Pass |
| TC-UC3-35 | A customer with an open rental that is not overdue can rent | FR-31, BR-12 | `RentalHandlerTest` | Pass |
| TC-UC3-36 | 4a.3: a new customer gets the next customer ID | Contract 12, FR-31, DR-18 | `RentalHandlerTest` | Pass |
| TC-UC3-37 | An available item is added with description, fee per day and deposit, and held | Contract 13, FR-32, FR-33 | `RentalHandlerTest` | Pass |
| TC-UC3-38 | The same item twice is refused without a second hold | FR-33 | `RentalHandlerTest` | Pass |
| TC-UC3-39 | Unknown serial number: nothing is added | FR-32 | `RentalHandlerTest` | Pass |
| TC-UC3-40 | An item Rented or Under maintenance is refused with its status | FR-33, BR-11 | `RentalHandlerTest` | Pass |
| TC-UC3-41 | An item held at another register is refused | FR-33, DC-05 | `RentalHandlerTest` | Pass |
| TC-UC3-42 | Store database down: rent from the local copy and keep a local hold | AD-05 | `RentalHandlerTest` | Pass |
| TC-UC3-43 | The period gives fee, due date and deposit of the line | Contract 14, FR-34 | `RentalHandlerTest` | Pass |
| TC-UC3-44 | Another period or a wrong line is refused; 8a: a new period can be chosen | BR-15 | `RentalHandlerTest` | Pass |
| TC-UC3-45 | End: tax of the Tax Calculator on the fee, total = fee + tax + deposit | Contract 15, FR-35, BR-10 | `RentalHandlerTest` | Pass |
| TC-UC3-46 | Tax Calculator not available: default rate and the mark tax to be corrected | IR-05 | `RentalHandlerTest` | Pass |
| TC-UC3-47 | End refused while a line has no period | Contract 15 | `RentalHandlerTest` | Pass |
| TC-UC3-48 | Main success scenario until the end: known customer, two items with 1 and 3 days, totals | FR-30 to FR-35 | `RentalHandlerTest` | Pass |
| TC-UC3-49 | Cancel: the holds are removed, the item stays Available, the rental is dropped | FR-36 | `RentalHandlerTest` | Pass |

#### 5.5.2 System API cases (level: integration)

The routes of `RentalController` (system_interfaces.md §3.4) with the real `RentalHandler`, the local database with the test data (SQLite in memory), the Tax Calculator stub and a fake store database. Test class `RentalControllerTest`.

| ID | Title and expected result | Requirements | Status |
|---|---|---|---|
| TC-API-20 | `POST /api/rentals` answers 201 with the rental ID; a second rental is 201 and cancels the one that was left (its path is then 404); an unknown rental in the path is 404 | Contract 10, FR-30 | Pass |
| TC-API-21 | `PUT …/customer`: unknown customer 404 (4a), customer with an overdue rental 409 (5a), missing ID 400; `POST …/customer` answers 201 with a new customer ID (4a.3) | FR-31, BR-12, DR-18 | Pass |
| TC-API-22 | `POST …/lines`: unknown serial number 404 (7a), rented kayak 409 (7b), the available kayak gives description, fee per day and deposit; the same kayak twice is 409. `PUT …/lines/{n}/period`: 5 days, a wrong line or a line number that is not a number is 400; 3 days gives fee 75.00, due date and deposit 100.00 | FR-32 to FR-34, BR-11, BR-15 | Pass |
| TC-API-23 | Main success scenario through the API: new customer, kayak for 3 days, `POST …/end` (fee 75.00, tax 6.19, deposit 100.00, total 181.19), cash 100.00 is 422, an unknown tender is 400, cash 200.00 is APPROVED with change 18.81 and a receipt number | FR-30 to FR-35, FR-37, BR-10 | Pass |
| TC-API-24 | `POST …/end` without lines or with a line without period is 409; payment before the end is 409; `DELETE /api/rentals/{id}` answers 204, removes the hold and keeps the kayak Available | FR-35, FR-36, BR-18 | Pass |

#### 5.5.3 Integration cases with SQLite (level: integration)

The real `RentalHandler`, the real SQLite repositories, the real cash payment method and the test data of register R01 (`RegisterFixture`); the store database is a fake that can be down. Each case checks what UC3 saved in the local database. Test class `RentalWithSqliteTest`.

| ID | Title and expected result | Requirements | Status |
|---|---|---|---|
| TC-UC3-INT-01 | A new customer rents the kayak KY-0002 for 3 days and pays 200.00 in cash: `pos_transaction` (type RENTAL, customer, subtotal 75.00, tax 6.19, total 181.19), `rental_line` (3 days, due date, deposit), `payment` (tendered 200.00, change 18.81), `customer`, `accounting_queue` and `store_sync_list` are saved; the kayak is Rented | FR-37, FR-38, DR-07, DR-18 | Pass |
| TC-UC3-INT-02 | An unknown customer, a rented kayak and a cancelled rental save nothing: no transaction, line or Accounting record; KY-0002 stays Available and its hold is removed | FR-31, FR-33, FR-36 | Pass |
| TC-UC3-INT-03 | The customer of the test data can rent on 4 Dec 2026 but not on 16 Dec 2026, when the kayak KY-0001 saved in the local database (due 6 Dec) is overdue | FR-31, BR-12 | Pass |
| TC-UC3-INT-04 | Store database down: the customer of the local copy can rent, KY-0002 is held in `local_hold` for the rental, the rental is saved and waits in `store_sync_list` | AD-05, DC-05, FR-33 | Pass |
| TC-UC3-INT-05 | Tax Calculator down (adapter with the stub offline): the default tax rate of the settings is used on the fee and the rental is saved with `tax_to_correct` | FR-35, IR-05, BR-10 | Pass |
| TC-UC3-INT-06 | The saved rental is read back as an open rental of its customer and of its kayak, with due date, fee and deposit; the kayak cannot be rented again and the customer can rent again | FR-38, BR-11, BR-12 | Pass |

### 5.6 Acceptance test cases of SRS §4.1 (AC-01 to AC-05)

Owner: Avni. The acceptance criteria AC-01 to AC-05 of SRS §4.1 (UC1) are written below as test cases in the template of section 5. The SRS examples use items 1001 and 1002 and a tax of 10 %; the cases use the test data and the stubs of the project instead, so the expected amounts are different but the criteria are the same. They are run on the whole POS (screens or system API, real handlers, SQLite, stubs). The behaviour of a stub is set as written in the case (card reader `CardReaderDriver.presentCard`, `PaymentServiceStub.setDelay`). The column *Covered today by* lists the automated cases that also check part of the criterion. The acceptance run was made on 22 Dec with `SaleAcceptanceTest` (one test for each case, two for AC-05) and all five cases are Pass; the results are in the test report, section 4.1.

| ID | Case | UC1 flow | Covered today by |
|---|---|---|---|
| AC-01 | Normal sale, credit card approved | Main scenario | TC-UC1-15, TC-UC1-16, TC-API-01 |
| AC-02 | Invalid item identifier | Ext. 4a | TC-UC1-17, TC-API-02 |
| AC-03 | Cash payment with change | Ext. 9a | TC-UC1-10, TC-UC1-20, TC-API-01 |
| AC-04 | Credit card declined | Ext. 9b2a | TC-UC1-13 |
| AC-05 | Payment Service not available | Ext. 9b2b | TC-UC1-14, TC-UC1-21 |

#### AC-01 – Normal sale, credit card approved

| Field | Content |
|---|---|
| ID | AC-01 |
| Title | A sale of two items paid by credit card and approved |
| Requirements | FR-01, FR-02, FR-04, FR-08, FR-10, FR-13 to FR-16, BR-01, BR-13, BR-14 |
| Level | Acceptance |
| Preconditions | POS started with the wiring of `PosApplication` and the stubs (DC-01); cashier session `R01-S0001` open (UC4); local test data: `P-1001` Tent 2 persons 89.99 (stock 4), `P-1002` Camping stove 34.50 (stock 10); Tax Calculator stub 8.25 % per line; the card reader presents the demo card (`tok-demo-4242`), the Payment Service stub approves it |
| Steps | 1. New sale. 2. Enter `P-1001`, quantity 1. 3. Enter `P-1002`, quantity 2. 4. End the sale. 5. Pay by credit card 172.10 |
| Expected result | After step 2 the line shows Tent 2 persons 89.99 and subtotal 89.99; after step 3 Camping stove 2 x 34.50 = 69.00 and subtotal 158.99. After step 4: tax 13.11 (7.42 + 5.69), total 172.10. After step 5: APPROVED with authorization code and last 4 digits 4242; the sale is saved with its lines, tax, total, tender, authorization code and cashier; stock of `P-1001` is 3 and of `P-1002` is 8; the receipt is printed with only the last 4 digits; an Accounting record is queued |
| Data | Amounts 89.99, 69.00, 158.99, 13.11, 172.10; card token `tok-demo-4242` |
| Status | Pass (22 Dec, `SaleAcceptanceTest`, test report 4.1) |

#### AC-02 – Invalid item identifier

| Field | Content |
|---|---|
| ID | AC-02 |
| Title | An item identifier that is not in the catalog is rejected and the sale goes on |
| Requirements | FR-03 |
| Level | Acceptance |
| Preconditions | POS started with the wiring of `PosApplication` and the stubs (DC-01); cashier session `R01-S0001` open (UC4); local test data: `P-1001` Tent 2 persons 89.99 (stock 4), `P-1002` Camping stove 34.50 (stock 10); Tax Calculator stub 8.25 % per line; a sale is open with `P-1001` (subtotal 89.99) |
| Steps | 1. Enter item `P-9999`, quantity 1. 2. Enter `P-1002`, quantity 1 |
| Expected result | Step 1: error *Unknown item P-9999* (404 `UNKNOWN_ITEM`), no line is added, the subtotal stays 89.99. Step 2: the line is added and the subtotal is 124.49; the sale can be ended and paid |
| Data | `P-9999` (not in the catalog) |
| Status | Pass (22 Dec, `SaleAcceptanceTest`, test report 4.1) |

#### AC-03 – Cash payment with change

| Field | Content |
|---|---|
| ID | AC-03 |
| Title | Cash lower than the total is refused; then cash with change completes the sale |
| Requirements | FR-09, BR-06 |
| Level | Acceptance |
| Preconditions | POS started with the wiring of `PosApplication` and the stubs (DC-01); cashier session `R01-S0001` open (UC4); local test data: `P-1001` Tent 2 persons 89.99 (stock 4), `P-1002` Camping stove 34.50 (stock 10); Tax Calculator stub 8.25 % per line; the sale of AC-01 is ended (total 172.10) |
| Steps | 1. Pay cash 100.00. 2. Pay cash 200.00 |
| Expected result | Step 1: refused (422 `WRONG_AMOUNT`), the sale is not completed and nothing is saved. Step 2: APPROVED, change due 27.90, the cash drawer opens; the cash payment is saved with the amount tendered and the change, the sale is completed and the receipt is printed |
| Data | 100.00, 200.00, change 27.90 |
| Status | Pass (22 Dec, `SaleAcceptanceTest`, test report 4.1) |

#### AC-04 – Credit card declined

| Field | Content |
|---|---|
| ID | AC-04 |
| Title | A declined card keeps the sale open; cash completes it |
| Requirements | FR-11, BR-05 |
| Level | Acceptance |
| Preconditions | POS started with the wiring of `PosApplication` and the stubs (DC-01); cashier session `R01-S0001` open (UC4); local test data: `P-1001` Tent 2 persons 89.99 (stock 4), `P-1002` Camping stove 34.50 (stock 10); Tax Calculator stub 8.25 % per line; the sale of AC-01 is ended (total 172.10); the card reader presents a card whose token starts with `DECLINE`, which the Payment Service stub declines |
| Steps | 1. Pay by credit card 172.10. 2. Pay cash 200.00 |
| Expected result | Step 1: DECLINED with the reason *insufficient funds*; the sale stays open: no sale saved, stock unchanged (`P-1001` 4, `P-1002` 10), no receipt, no Accounting record. Step 2: as AC-03 step 2 |
| Data | Card token `DECLINE-0001` |
| Status | Pass (22 Dec, `SaleAcceptanceTest`, test report 4.1) |

#### AC-05 – Payment Service not available

| Field | Content |
|---|---|
| ID | AC-05 |
| Title | No answer of the Payment Service within 10 s: the sale stays open; retry or cash |
| Requirements | FR-11, IR-02, IR-10, BR-05, NFR-19 |
| Level | Acceptance |
| Preconditions | POS started with the wiring of `PosApplication` and the stubs (DC-01); cashier session `R01-S0001` open (UC4); local test data: `P-1001` Tent 2 persons 89.99 (stock 4), `P-1002` Camping stove 34.50 (stock 10); Tax Calculator stub 8.25 % per line; the sale of AC-01 is ended (total 172.10); `PaymentServiceStub.setDelay` longer than the 10 s timeout of `PaymentServiceAdapter` |
| Steps | 1. Pay by credit card 172.10. 2. Set the delay back to 0 and retry the card payment. 3. (Other run) After step 1, pay cash 200.00 instead |
| Expected result | Step 1: after 10 s the answer is NOT_AVAILABLE and the cashier sees *Card payment not available*; the failed call is in the event log without card data or other personal data; no card payment is completed. Step 2: the retry uses the same transaction ID and is APPROVED once (no double charge). Step 3: the card authorization is voided first, then the cash payment completes the sale as in AC-03 |
| Data | Delay 11 s |
| Status | Pass (22 Dec, `SaleAcceptanceTest`, test report 4.1) |

## 6. Traceability

### 6.1 Rules

- Every FR is covered by at least one test case, or has a verification method of the SRS that is not Test (then it is in the checklists of section 3).
- Every test case names the requirements it covers (field *Requirements*), and every requirement has the IDs of its test cases in the traceability table of v0.2.
- Every Contract (1 to 37) has at least one test case on the operation of the handler; every extension of a use case has one acceptance test (UC1 to UC5).

### 6.2 Functional requirements (by group)

| Requirements | Use case | Main level | Verification (SRS §4) | Owner of the tests | Planned |
|---|---|---|---|---|---|
| FR-01 to FR-19 | UC1 Process Sale | Unit, integration, acceptance (AC-01 to AC-05 of SRS §4.1) | Test | Alfonso | W13 main scenario, W14 extensions |
| FR-20 to FR-29 | UC2 Handle Returns | Unit, integration, acceptance | Test | Yasmine | W13 main scenario, W14 extensions |
| FR-30 to FR-39, FR-64 to FR-67 | UC3 Process Rental | Unit, integration, acceptance | Test | Avni | W13 main scenario, W14 extensions |
| FR-40 to FR-49, FR-60 to FR-63, FR-74, FR-75 | UC4 Start Up, login, close session, session review | Unit, integration, acceptance | Test | Josué | W13 main scenario, W14 extensions |
| FR-50 to FR-59, FR-72, FR-73 | UC5 Return Rental | Unit, integration, acceptance | Test (TC-UC5-01 to TC-UC5-34, TC-API-10 to TC-API-13) | Alfonso, Borja | W13 main scenario, W14 extensions, W15 database |
| FR-68 to FR-70, FR-76, FR-77 | Store manager functions (reorder list, tax rate, disable employee, Accounting queue, pending card refunds) | Integration | Test | Owner of the handler (`ManagerHandler`) | W14 |
| FR-71 | Receipts of all types | Inspection | Test / Inspection | Haifa | W15 |

The detailed table (one row per FR with the test case IDs) is in v0.2.

### 6.3 Quality, interface and data requirements

| Requirement | Verification | How we check it | Level |
|---|---|---|---|
| NFR-01, NFR-02 (response times) | Test | 200 registrations on the reference setup, 95th percentile; 50 records in the Accounting queue with all systems answering | Integration |
| NFR-03 (availability) | Analysis | Availability computed from the application log; done for the report, not in the code tests | Analysis |
| NFR-04 (sale saved without network) | Demonstration | Simulated network drop; the sale is stored locally | Acceptance |
| NFR-05, NFR-06 (usability) | Demonstration / Test | User test with the prototype; counting of clicks | Demonstration |
| NFR-07 (roles) | Test | Override and approval refused for a cashier, accepted for a store manager | Integration |
| NFR-08, NFR-20 (PIN hash, encryption) | Inspection | Code review; test that no PIN is in the log or the database | Unit, inspection |
| NFR-09 (new payment method) | Demonstration | A dummy payment method added through the `PaymentMethod` interface | Demonstration |
| NFR-10 (printers and scanners) | Inspection | Hardware list | Inspection |
| NFR-11, NFR-12 (card data, personal data) | Inspection | The checklist of SRS §4 | Inspection |
| NFR-13 to NFR-18 (screens) | Inspection / Demonstration | The screens against the prototype and the UI design | Inspection |
| NFR-19 (timeouts) | Test | Stubs that answer after 5 s and 10 s or never; the fallback of the design applies | Unit, integration |
| IR-01 to IR-10, IR-15 to IR-17 | Test | Integration tests with the simulators | Integration |
| IR-11 to IR-14 | Demonstration | Simulators of the scanner, card reader, printer and drawer | Demonstration |
| DR-01 to DR-20 | Inspection / Test | The schema and the repositories; restart (DR-13); money amounts in cents (DR-17) | Unit, integration |
| BR-01 to BR-18 | Test | Checked in the functional tests of the use cases where the rule applies | Unit, integration |
| DC-01 to DC-09 | Inspection | Review of the code against the architecture (layers, simulated systems) | Inspection |

### 6.4 Traceability of UC4 (Josué)

Every FR of UC4 (FR-40 to FR-49, FR-60 to FR-63, FR-74, FR-75) has at least one case. FR-46 (local copy of the employee list) is covered by TC-UC4-08 and TC-UC4-104; FR-42 and FR-48 are covered at unit level for the start-up only and fully by the integration cases TC-UC4-101 to 103. FR-49 (main screen with name and register ID) is a screen requirement: the unit cases check the data (name, register ID), the screen is an inspection against the prototype (section 6.3, NFR-13 to NFR-18).

**By requirement**

| Requirement | Test cases |
|---|---|
| FR-40 | TC-UC4-20, TC-UC4-30, TC-UC4-81, TC-UC4-100 |
| FR-41 | TC-UC4-01, TC-UC4-02, TC-UC4-03, TC-UC4-100 |
| FR-42 | TC-UC4-01, TC-UC4-100, TC-UC4-102, TC-UC4-103 |
| FR-43 | TC-UC4-20, TC-UC4-21, TC-UC4-22, TC-UC4-100 |
| FR-44 | TC-UC4-20, TC-UC4-21, TC-UC4-109 |
| FR-45 | TC-UC4-23, TC-UC4-28, TC-UC4-76, TC-UC4-77, TC-UC4-104, TC-UC4-105 |
| FR-46 | TC-UC4-08, TC-UC4-104 |
| FR-47 | TC-UC4-30, TC-UC4-31, TC-UC4-32, TC-UC4-100 |
| FR-48 | TC-UC4-04, TC-UC4-101 |
| FR-49 | TC-UC4-01, TC-UC4-20, TC-UC4-100 |
| FR-60 | TC-UC4-36, TC-UC4-61, TC-UC4-107 |
| FR-61 | TC-UC4-37, TC-UC4-41 |
| FR-62 | TC-UC4-40, TC-UC4-62, TC-UC4-63, TC-UC4-106 |
| FR-63 | TC-UC4-04, TC-UC4-68, TC-UC4-101 |
| FR-74 | TC-UC4-45, TC-UC4-66, TC-UC4-106 |
| FR-75 | TC-UC4-50, TC-UC4-69, TC-UC4-106, TC-UC4-58 |
| IR-07 | TC-UC4-102, TC-UC4-103 |
| IR-08 | TC-UC4-20, TC-UC4-21, TC-UC4-22 |
| IR-09 | TC-UC4-08, TC-UC4-09, TC-UC4-23, TC-UC4-25, TC-UC4-104 |
| IR-10 | TC-UC4-102 |
| IR-14 | TC-UC4-37, TC-UC4-38 |
| IR-15 | TC-UC4-06, TC-UC4-07 |
| IR-17 | TC-UC4-10, TC-UC4-11, TC-UC4-12, TC-UC4-13, TC-UC4-14 |
| BR-04 | TC-UC4-52, TC-UC4-72, TC-UC4-75 |
| BR-13 | TC-UC4-30, TC-UC4-100 |
| BR-17 | TC-UC4-44, TC-UC4-45, TC-UC4-65, TC-UC4-66, TC-UC4-106 |
| DR-09 | TC-UC4-30, TC-UC4-35, TC-UC4-82 |
| DR-11 | TC-UC4-95, TC-UC4-96, TC-UC4-109 |
| NFR-02 | TC-UC4-18, TC-UC4-108 |
| NFR-07 | TC-UC4-52, TC-UC4-74, TC-UC4-106 |
| NFR-08 | TC-UC4-18, TC-UC4-49, TC-UC4-57, TC-UC4-78, TC-UC4-99, TC-UC4-109 |
| NFR-19 | TC-UC4-108 |
| AD-05 | TC-UC4-11, TC-UC4-53, TC-UC4-56 |
| AD-07 | TC-UC4-07, TC-UC4-108 |

**By contract**

| Contract | Operation | Test cases |
|---|---|---|
| 16 | `startUp` | TC-UC4-01, TC-UC4-02, TC-UC4-03, TC-UC4-04, TC-UC4-05, TC-UC4-06, TC-UC4-07, TC-UC4-08, TC-UC4-09, TC-UC4-10, TC-UC4-11, TC-UC4-12, TC-UC4-13, TC-UC4-14, TC-UC4-15, TC-UC4-16, TC-UC4-17, TC-UC4-18, TC-UC4-101, TC-UC4-102, TC-UC4-103, TC-UC4-108 |
| 17 | `logIn` | TC-UC4-20, TC-UC4-21, TC-UC4-22, TC-UC4-23, TC-UC4-24, TC-UC4-25, TC-UC4-26, TC-UC4-27, TC-UC4-28, TC-UC4-29, TC-UC4-104, TC-UC4-105 |
| 18 | `enterOpeningCash` | TC-UC4-30, TC-UC4-31, TC-UC4-32, TC-UC4-33, TC-UC4-34, TC-UC4-35, TC-UC4-81 |
| 19 | `closeSession` | TC-UC4-36, TC-UC4-37, TC-UC4-38, TC-UC4-39, TC-UC4-61, TC-UC4-107 |
| 20 | `enterClosingCash` | TC-UC4-40, TC-UC4-41, TC-UC4-42, TC-UC4-43, TC-UC4-63, TC-UC4-64 |
| 21 | `confirmCloseSession` | TC-UC4-44, TC-UC4-45, TC-UC4-46, TC-UC4-47, TC-UC4-48, TC-UC4-65, TC-UC4-66, TC-UC4-67 |
| 29 | `confirmSessionReview` | TC-UC4-50, TC-UC4-51, TC-UC4-52, TC-UC4-53, TC-UC4-54, TC-UC4-55, TC-UC4-56, TC-UC4-57, TC-UC4-58, TC-UC4-69, TC-UC4-70, TC-UC4-71, TC-UC4-106 |

**By extension of the use case**

| Extension of UC4 | Test cases |
|---|---|
| `*a` crash and restart | TC-UC4-04, 05, 68, 101 |
| 2a catalog or stored data not available | TC-UC4-02, 03 |
| 3a Accounting System not available | TC-UC4-102 |
| 3b Accounting System does not acknowledge | TC-UC4-103 |
| 6a unknown or not an active cashier | TC-UC4-21, 22, 90, 91, 92 |
| 6b wrong PIN | TC-UC4-21, 96 |
| 6c HR System not available (6c1 to 6c4) | TC-UC4-23, 24, 25, 26, 27, 28, 76, 77, 104, 105 |
| 8a opening cash not valid | TC-UC4-32, 33 |
| Close session 2a open transaction | TC-UC4-36, 61, 107 |
| Close session 3a closing cash not valid | TC-UC4-41 |
| Close session 4a difference up to 5.00 | TC-UC4-44, 65 |
| Close session 4b difference above 5.00, review | TC-UC4-45, 66, 50 to 57, 106 |

### 6.4.1 Traceability of UC4, W14 additions (Josué)

| Requirement | Test cases |
|---|---|
| FR-17 | TC-UC4-159, TC-UC4-160, TC-UC4-161, TC-API-48 |
| FR-19, FR-68 | TC-UC4-170, TC-UC4-171, TC-API-61 |
| FR-41, FR-42 | TC-UC4-110, TC-UC4-111, TC-UC4-130, TC-UC4-132, TC-API-45 |
| FR-69 | TC-UC4-180, TC-UC4-181, TC-UC4-196, TC-UC4-197, TC-API-66 |
| FR-70 | TC-UC4-182, TC-API-67 |
| FR-74 | TC-UC4-174, TC-UC4-198, TC-API-62 |
| FR-75 | TC-API-68 |
| FR-76 | TC-UC4-137, TC-UC4-138, TC-UC4-138b, TC-UC4-155, TC-UC4-162, TC-UC4-176, TC-UC4-183, TC-API-46, TC-API-64, TC-API-70 |
| FR-77 | TC-UC4-157, TC-UC4-164, TC-UC4-212, TC-API-47 |
| IR-07, DR-12 | TC-UC4-132, TC-UC4-134, TC-UC4-135, TC-UC4-137, TC-UC4-138 |
| IR-10 | TC-UC4-114, TC-UC4-115, TC-UC4-134 |
| IR-17 | TC-UC4-184, TC-UC4-185, TC-UC4-199, TC-API-69 |
| NFR-15 | TC-UC4-150 to TC-UC4-154, TC-UC4-122, TC-UC4-190 to TC-UC4-192, TC-API-46 |
| BR-04, NFR-07 | TC-UC4-172, TC-API-41, TC-API-60 |
| AD-05 | TC-UC4-113, TC-UC4-163, TC-UC4-174, TC-UC4-175, TC-UC4-177 to TC-UC4-179, TC-UC4-195, TC-UC4-198, TC-UC4-200 to TC-UC4-205, TC-UC4-210, TC-API-62, TC-API-63, TC-API-65 |

### 6.5 Traceability of UC2 (Yasmine)

Every FR of UC2 (FR-20 to FR-29) has at least one case. The approval of a cash refund (Contract 9), the status check of a pending card refund (Contract 30) and the check (9c) are covered by TC-UC2-40 to TC-UC2-46 and the routes by TC-API-30 to TC-API-32. The card refund (FR-26) is covered by TC-UC2-47 to TC-UC2-50; the acceptance case TC-UC2-51 (cash and card, with the simulators) is in section 5.3.2. FR-28 (sending to the Accounting System) is covered up to the creation of the record and its saving with the return (TC-UC2-36); the sending is tested with the `AccountingSender`. FR-29 (receipt number of the original sale on the receipt) is covered by TC-UC2-53 and TC-UC2-51.

| Requirement | Test cases |
|---|---|
| FR-20 | TC-UC2-11, TC-UC2-16 |
| FR-21 | TC-UC2-05, TC-UC2-06, TC-UC2-07, TC-UC2-08, TC-UC2-23, TC-UC2-24, TC-UC2-25, TC-UC2-26, TC-UC2-27, TC-UC2-28 |
| FR-22 | TC-UC2-04, TC-UC2-09, TC-UC2-10, TC-UC2-17, TC-UC2-18, TC-UC2-19, TC-UC2-20, TC-UC2-21, TC-UC2-29, TC-UC2-30, TC-UC2-31, TC-UC2-38 |
| FR-23 | TC-UC2-01, TC-UC2-02, TC-UC2-03, TC-UC2-17, TC-UC2-29, TC-UC2-36 |
| FR-24 | TC-UC2-12, TC-UC2-13, TC-API-31 |
| FR-25 | TC-UC2-32, TC-UC2-34, TC-UC2-35, TC-UC2-36, TC-UC2-39, TC-UC2-40, TC-UC2-41, TC-UC2-43, TC-UC2-45, TC-UC2-46, TC-UC2-48, TC-API-30, TC-API-32 |
| FR-26 | TC-UC2-32, TC-UC2-42, TC-UC2-44, TC-UC2-47, TC-UC2-48, TC-UC2-49, TC-UC2-50, TC-UC2-51 |
| FR-27 | TC-UC2-36 |
| FR-28 | TC-UC2-36 |
| FR-29 | TC-UC2-36, TC-UC2-37, TC-UC2-40, TC-UC2-51, TC-UC2-53, TC-API-30 |
| FR-77 (pending refunds) | TC-UC2-33, TC-UC2-42, TC-UC2-43, TC-UC2-44, TC-UC2-45, TC-UC2-49, TC-UC2-52, TC-API-30, TC-API-32 |

### 6.6 Traceability of UC3 (Avni)

Every FR of UC3 (FR-30 to FR-39) has at least one case. Of the card and check payment of a rental (FR-64 to FR-67), only the declined card and the card without an answer are covered (FR-66); an approved card (FR-64), the check (FR-65) and a card that cannot be read (FR-67) use the same payment methods as UC1 (TC-UC1-11, TC-UC1-12), but have no case of their own for a rental yet.

| Requirement | Test cases |
|---|---|
| FR-30 | TC-UC3-15, TC-UC3-29, TC-UC3-48, TC-API-20, TC-API-23 |
| FR-31 | TC-UC3-05, TC-UC3-10, TC-UC3-17, TC-UC3-18, TC-UC3-31, TC-UC3-32, TC-UC3-33, TC-UC3-34, TC-UC3-35, TC-UC3-36, TC-UC3-48, TC-API-21, TC-API-23, TC-UC3-INT-02, TC-UC3-INT-03 |
| FR-32 | TC-UC3-06, TC-UC3-19, TC-UC3-20, TC-UC3-37, TC-UC3-39, TC-UC3-48, TC-API-22, TC-API-23 |
| FR-33 | TC-UC3-37, TC-UC3-38, TC-UC3-40, TC-UC3-41, TC-UC3-48, TC-API-22, TC-API-23, TC-UC3-INT-02, TC-UC3-INT-04 |
| FR-34 | TC-UC3-01, TC-UC3-04, TC-UC3-43, TC-UC3-48, TC-API-22, TC-API-23 |
| FR-35 | TC-UC3-12, TC-UC3-45, TC-UC3-48, TC-API-23, TC-API-24, TC-UC3-INT-05 |
| FR-36 | TC-UC3-26, TC-UC3-49, TC-API-24, TC-UC3-INT-02 |
| FR-37 | TC-UC3-22, TC-UC3-23, TC-API-23, TC-UC3-INT-01 |
| FR-38 | TC-UC3-16, TC-UC3-21, TC-UC3-22, TC-UC3-INT-01, TC-UC3-INT-06 |
| FR-39 | TC-UC3-22 |
| FR-64 | No case yet (see below) |
| FR-65 | No case yet (see below) |
| FR-66 | TC-UC3-24, TC-UC3-25 |
| FR-67 | No case yet (see below) |
| BR-10 | TC-UC3-11, TC-UC3-12, TC-UC3-13, TC-UC3-45, TC-API-23, TC-UC3-INT-05 |
| BR-11 | TC-UC3-16, TC-UC3-21, TC-UC3-40, TC-API-22, TC-UC3-INT-06 |
| BR-12 | TC-UC3-05, TC-UC3-10, TC-UC3-34, TC-UC3-35, TC-API-21, TC-UC3-INT-03, TC-UC3-INT-06 |
| BR-15 | TC-UC3-02, TC-UC3-03, TC-UC3-09, TC-UC3-44, TC-API-22 |
| BR-18 | TC-UC3-23, TC-API-24 |
| IR-04 | TC-UC3-11 |
| IR-05 | TC-UC3-13, TC-UC3-46, TC-UC3-INT-05 |
| IR-15 | TC-UC3-25, TC-UC3-26 |
| DR-07 | TC-UC3-07, TC-UC3-INT-01 |
| DR-18 | TC-UC3-18, TC-UC3-36, TC-API-21, TC-UC3-INT-01 |

## 7. Test data

- The data of `tests/resources/db` (one register, three products, one sale, one rental, one hold) is the base for the tests of all use cases. A test that needs more data creates it itself.
- The Tax Calculator stub returns 10 % of the subtotal (as in SRS §4.1), so that expected totals can be computed by hand. Amounts are always in cents (`Money`, half-up rounding).
- Each external-system stub has a mode for every case of the interface: approved, declined, no answer, answer after the timeout, `PROCESSING` (card refund). A test sets the mode it needs.
- Test employees: one cashier, one store manager, one disabled employee, with known PINs. The PINs are in the test code only, never in a document.

## 8. Roles

| Role | Who |
|---|---|
| Test plan | Yasmine, Josué |
| Unit tests | The author of each class |
| Tests of UC1 / UC2 / UC3 / UC4 | Alfonso / Yasmine / Avni / Josué |
| Stubs of the external systems and their tests | Haifa |
| Databases, test data, repositories, StoreDatabaseSync | Borja |
| Test report (W15) and check of the traceability | Yasmine, Josué |

## 9. Entry and exit criteria

**Entry (a use case can be tested at acceptance level)**
- The main scenario of the use case runs, with its unit tests, and `mvn test` passes.
- The simulators and the test data of the use case exist.

**Exit (the use case is accepted)**
- Every test case of the use case is run, and every test case of a *Must* requirement passes.
- No open `bug` Issue with a *Must* requirement. Open Issues for *Should* and *Could* requirements are listed in the test report.
- The traceability table has a test case or a verification method for every requirement of the use case.

## 10. Schedule

| Week | Test activity |
|---|---|
| **W13** (now) | Test plan v0.1; skeleton of the tests; unit tests of the main scenario of each use case |
| **W14** | Test plan v0.2 with the detailed traceability table; alternative flows and error handling; integration tests; test cases from the SRS (§4.1 and the acceptance criteria of UC2 to UC5) |
| **W15** | Code complete and tested; inspection and demonstration checklists done; test report in `docs/testing/` |
| **W16** | Release notes with the known defects; pitch |

## 11. Risks

| Risk | Effect | What we do |
|---|---|---|
| Members who do not know Java well | Few and late tests | Setup guide (`src/README.md`); every class comes with one test; pair review of the first tests |
| Documents change after a review | Tests written for the old behaviour | Tests follow the contracts and the DSDs; a change of design is announced in an Issue |
| The simulated systems are too simple | Tests pass but real behaviour differs | Every case of `system_interfaces.md` has a stub mode; the interface list is reviewed with Haifa |
| Time: three weeks for code and tests | Extensions not tested | The main scenario first (W13), then the extensions in the order of the risk (money and data first: refunds, offline, rentals) |

## 12. Open points for v0.2

1. Decide in W14 if we set a coverage threshold with JaCoCo.
2. Decide the owner of the tests of UC5 and of the manager functions.
3. Write the detailed traceability table (one row per requirement, with the test case IDs).
4. Josué reviews the sections 5 and 6 and writes the test cases of UC4.
