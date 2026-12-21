# Team D – Task plan W15

Last update: 2026-12-21 · Owner: Alfonso (project lead)

**Goals of the week (increment 3, last week of code)**
1. Code complete: the last screens of the prototype on the API (login and opening cash, menu, close session, store manager) and the last gaps of the use cases.
2. Code tested: acceptance run of AC-01 to AC-05 and TC-UC2-51, whole suite with PostgreSQL.
3. Test report in `docs/testing/test_report.md`: what was run, the results and the open defects.

**Rules for the code** (same as W14)
- Code follows the DCD and the DSDs; a change of the design goes to its owner (Issue or message).
- One coherent change per commit, `W15 - <summary>; <description>`, `git pull --rebase` before every push.
- Every class or route you push comes with its tests.
- After Tue 22 Dec, 14:00 only fixes of what the tests find, no new features.

**Who does what**

| Who | Part |
|---|---|
| **Alfonso** | Receipt number of the original sale on the return receipt (FR-29) with Yasmine; structure of the test report and its summary; acceptance run with Avni; W15 report and team work log |
| **Yasmine** | Acceptance case TC-UC2-51 (return paid in cash and by card, through the API with the simulators); FR-29 with Alfonso; try S-07 in the browser with the demo data and fix what does not work; UC2 part of the test report |
| **Avni** | Run AC-01 to AC-05 on the whole POS and write their results in the test report; UC3 part of the test report |
| **Josué** | Storage gaps (`removeHold` audit, `CONFLICT_NOT_OPEN`); integration tests with PostgreSQL; close #73; storage and session part of the test report |
| **Haifa** | Login and opening cash, menu, close session and store manager screens calling the routes; pending refund mode of S-07 and S-09; try the store manager screens with the store database with Josué; update the diagrams for #75 and close it |
| **Borja** | Accounting record and Payment Service call for the refund of a closed rental conflict; whole test suite with Maven and PostgreSQL on his computer; DCD with the changes of W14 (`OpenRentalsResult`); UC5 part of the test report |

**Deadlines**

| When | What | Who |
|---|---|---|
| **Mon 21 Dec, 22:00** | Structure of the test report in `docs/testing/test_report.md`, so everyone can write their part | Alfonso |
| **Tue 22 Dec, 14:00** | Last screens and last gaps of the code, with their tests | Owners |
| **Tue 22 Dec, 18:00** | Acceptance run (AC-01 to AC-05, TC-UC2-51) and whole suite with PostgreSQL; defects as Issues | Avni, Yasmine, Josué, Borja |
| **Tue 22 Dec, 23:00** | Fixes of the defects; parts of the test report; individual work logs W15 | Owners · everyone |
| **Wed 23 Dec, 10:00** | W15 report (also software maintenance of W14) and team work log | Alfonso |

**Next week (for reference)**
- W16: release notes and investment pitch in `docs/release/`; final pitch on Wed 30 Dec.
