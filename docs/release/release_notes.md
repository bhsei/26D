# Release Notes – NewEra POS 1.0

Team D · Software Engineering · BUAA · Release (W16)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-24 | Alfonso | Structure, owners of each section, summary (§1), what is in the release (§2), run with the demo data (§3.1) and versions of the documents (§6) |

These notes describe the first release of NewEra POS: what it does, how to install and run it, how it was tested and what it does not do yet. The details are in the documents of section 6.

## 1. Summary

Owner: Alfonso.

NewEra POS is the point of sale of a store that sells and also rents equipment, such as kayaks and bikes. On one register the cashier sells, takes returns, rents equipment and takes it back, and pays in cash, by card or by check. The register keeps working when the network or an external system is down: it saves everything in its own database and sends it later.

| | |
|---|---|
| **Release** | NewEra POS 1.0, Wed 30 Dec 2026 |
| **Use cases** | UC1 Process Sale, UC2 Handle Returns, UC3 Process Rental, UC4 Start Up and cashier session, UC5 Return Rental |
| **Users** | Cashier; store manager (exceptions, close of session, reorder list) |
| **External systems** | Payment Service, Tax Calculator, Accounting System, HR System (stubs in this release, behind adapters) |
| **Technology** | Java 17, Javalin, Maven; SQLite on each register, PostgreSQL for the store database; the screens are web pages served by the register |
| **Size** | 177 classes, about 12,200 lines of code and 12,700 lines of tests |
| **Tests** | 597 automated tests on every push (GitHub Actions, with PostgreSQL); test report: 375 test cases, 0 failing |

## 2. What is in the release

Owner of each use case: its section. One short line per thing the user can do, in the words of the user, and the screen where it is done.

### 2.1 UC1 Process Sale (Yasmine)

> ⚠️ **To write (Yasmine).**

### 2.2 UC2 Handle Returns (Yasmine)

> ⚠️ **To write (Yasmine).**

### 2.3 UC3 Process Rental (Avni)

> ⚠️ **To write (Avni).**

### 2.4 UC4 Start Up and cashier session, store manager (Haifa)

> ⚠️ **To write (Haifa).**

### 2.5 UC5 Return Rental (Borja)

> ⚠️ **To write (Borja).**

## 3. Install and run

### 3.1 Run with the demo data (Alfonso)

Java 17 and Maven are needed.

| What | Command |
|---|---|
| Run the tests | `mvn test` |
| Start the POS with the demo data | `mvn compile exec:java -Dpos.demo=true`, then open http://localhost:7070 |
| Log in | Cashier `E-100`, PIN `1234`; store manager `E-200`, PIN `9999` (HR System stub) |

The demo data has 6 products to sell, 2 kayaks and 2 bikes to rent, and a rental of the kayak `KY-0001` by the customer `R01-C000001`, 2 days late, to show UC5. The local database is the file `newera-pos-R01.db`; delete it to start again. Without the store database the register works offline: a return (S-07) is refused, because it needs the store database (section 5).

### 3.2 Install with the PostgreSQL store database (Josué)

> ⚠️ **To write (Josué):** create the store database (schema and permissions of `src/main/resources/db/`), register R01 and the catalog, the settings of the register, and the `POS_TEST_PG_*` variables to run its tests.

## 4. How it was tested (Borja)

> ⚠️ **To write (Borja), from the test report v1.0:** the levels of test, the number of cases and their results, the acceptance run, and GitHub Actions.

## 5. Known limitations (Borja)

> ⚠️ **To write (Borja):** the limitations of section 7 of the test report, in the words of a store owner, and what the next release would change.

## 6. Documents of the release (Alfonso)

| Document | Version |
|---|---|
| [SRS](../requirements/SRS.md) | 1.4 |
| [Design Specification](../design/design_specification.md) (entry document of the design) | 1.1 |
| [Architecture description](../design/architecture.md) | 1.2 |
| [Detailed design](../design/detailed_design.md) | 1.1 |
| [Domain model](../design/domain_model.md), [SSDs](../design/system_sequence_diagrams.md), [operation contracts](../design/operation_contracts.md) | 1.1 |
| [System interfaces](../design/system_interfaces.md) | 1.5 |
| [Data model](../design/data_model.md) | 1.2 |
| [UI design](../design/ui_design.md) | 1.1 |
| [Test plan](../testing/test_plan.md) | 0.1 (W13), with the case list of W14 |
| [Test report](../testing/test_report.md) | ⚠️ 1.0 (Borja, Sun 27 Dec) |
| [Investment pitch](investment_pitch.md) | ⚠️ Alfonso, Sun 27 Dec |

## 7. Team

Alfonso Pinto (project lead), Haifa Chkoundali, Borja Nicolás, Yasmine Chkoundali, Josué Rodríguez, Avni Oflaz.
