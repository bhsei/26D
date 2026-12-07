# Test Plan – NewEra POS

Team D · Software Engineering · BUAA · Increment 3 (Implementation and test)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-07 | Yasmine Chkoundali, Josué | First draft: scope, test levels, tools, test case template, traceability of the FR and NFR to the test levels, schedule |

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
| **Status** | Not run / Pass / Fail, with the date and the commit of the last run |

Example (UC2, Contract 9):

| Field | Content |
|---|---|
| ID | TC-UC2-09 |
| Title | The manager approves a cash refund after a declined card refund |
| Requirements | FR-25, FR-26, NFR-07, NFR-08 |
| Level | Integration |
| Preconditions | Return saved, card refund `NEEDS_APPROVAL`; manager `M1` with the correct PIN |
| Steps | `approveCashRefund("M1", pin, "card declined")` |
| Expected result | A new `refund_status` row `CASH_PAID` with `approved_by = M1` and the reason; the `Refund` row is unchanged; the drawer is opened; the PIN is not logged |
| Status | Not run |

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
| FR-50 to FR-59, FR-72, FR-73 | UC5 Return Rental | Unit, integration, acceptance | Test | To be decided in the W14 plan | W14 |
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
