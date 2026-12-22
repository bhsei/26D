# Test Report – NewEra POS

Team D · Software Engineering · BUAA · Increment 3 (Implementation and test)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-22 | Alfonso | Structure of the report and owners of each section |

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
