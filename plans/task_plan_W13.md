# Team D – Task plan W13

Last update: 2026-12-03 · Owner: Alfonso (project lead)

> ⚠️ **DRAFT – to confirm:** the teacher's W13 instructions have not been published yet. Deadlines marked *(course)* will be updated when they are.

**Goals of the week (start of increment 3)**
1. Set up the code base in `src/` from the design v1.1 (layers and packages of `architecture.md`, tables of the data model, classes of the DCD).
2. Implement the main success scenario of each use case of increment 3, following our own design sequence diagrams.
3. Write the test plan and the first unit tests (`tests/`, `docs/testing/`), since the course topic this week is software testing.

**Rules for the code**
- Code follows the DCD and the DSDs. If the code needs a change in the design, open an Issue and tell the design owner; don't change the design silently.
- One coherent change per commit, `W13 - <summary>; <description>`, `git pull --rebase` before every push, no merge commits.
- Every class you push comes with at least one unit test in `tests/`.
- External systems (Payment Service, Accounting, Tax, store database) are simulated, as in DC-01.

**Decision to take first (AD-03)**
AD-03 says the web framework (Spring Boot or Javalin) and the build tool are fixed at the start of increment 3. Proposal: **Javalin + Maven + JUnit 5**, SQLite and PostgreSQL through JDBC (AD-05). Javalin is small and close to our design (one handler per operation of `ui.api`), with no hidden configuration; Spring Boot does more for us but is harder to learn in three weeks for the members who don't know Java. Comments until Fri 4 Dec 12:00, then it is written in `architecture.md` (AD-03, v1.2).

**Who does what**

| Who | Part | Folder |
|---|---|---|
| **Alfonso** | UC1 Process Sale (contracts 1–8 and 31–37), project skeleton and build | `src/` |
| **Yasmine** | UC2 Handle Returns (contracts 9 and 30) and the refund jobs | `src/` |
| **Avni** | UC3 Process Rental (contracts 10–15) | `src/` |
| **Josué** | UC4 Start Up and cashier session | `src/` |
| **Haifa** | UI screens on top of the prototype v0.5, simulated external systems | `src/` |
| **Borja** | Repositories, local and store database (data model v1.1), StoreDatabaseSync | `src/` |
| **Everyone** | Unit tests of your own classes | `tests/` |
| **Yasmine + Josué** | Test plan v0.1 (scope, levels, tools, test case template, traceability to FR/NFR) | `docs/testing/test_plan.md` |

**Deadlines**

| When | What | Who |
|---|---|---|
| **Fri 4 Dec, 12:00** | Framework and build tool fixed (AD-03) | Alfonso |
| **Fri 4 Dec, 20:00** | Skeleton in `src/`: build file, packages per layer, empty classes of the DCD, setup guide for the members who don't know Java (AD-03) | Alfonso, Borja |
| **Sun 6 Dec, 20:00** | Database schema and repositories working with test data | Borja |
| **Sun 6 Dec, 20:00** | Test plan v0.1 | Yasmine, Josué |
| **Tue 8 Dec, 20:00** | Main success scenario of each use case running, with its unit tests | UC owners |
| **Tue 8 Dec, 20:00** | Individual work log W13 | Everyone |
| **Wed 9 Dec, 10:00** | W13 report and team work log | Alfonso |

**Next weeks (for reference)**
- W14: alternative flows and error handling, integration tests, test cases from the SRS.
- W15: code complete and tested, test report in `docs/testing/`.
- W16: release notes and pitch in `docs/release/`.
