# Individual Work Log - Josué Rodríguez
Team: D · Project: NewEra POS / Role: Quality and Requirements

### W01
**What I did:** Read the initial project description and learned the team tools. Looked for possible project ideas.
**Hours:** 2
**Problems:** We had several ideas and needed time to agree on one.
**Next:** Learn how the course expects the repository to be organized.

### W02
**What I did:** Learned about software characteristics and quality models. Studied the ISO/IEC 25010 standard.
**Hours:** 1.5
**Problems:** It was difficult to turn abstract qualities into measurable targets.
**Next:** Draft the quality goals for our project.

### W03
**What I did:** Holiday week, no project work.
**Hours:** 0
**Problems:** None.
**Next:** Resume work on the requirements phase.

### W04
**What I did:** Studied software engineering overview and process models. Agreed with the team to use 3 increments.
**Hours:** 1
**Problems:** The team had some communication issues regarding deadlines.
**Next:** Start writing the quality goals document.

### W05
**What I did:** Wrote the Quality Goals document (`docs/requirements/quality_goals.md`). Defined why reliability, usability, performance efficiency, security, maintainability, and compatibility matter.
**Hours:** 3
**Problems:** Defining measurable targets is harder than it looks.
**Next:** Upload the document to GitHub and prepare for the W06 tasks.

### W06
**What I did:** 
- Created the Requirements Conventions document including the ID scheme, MoSCoW priorities, and rules for writing good requirements.
- Converted my Quality Goals into formal Non-Functional Requirements (NFR-01 to NFR-09).
- Built the Traceability Matrix for UC1, aligning it with SRS requirements (FR-01 to FR-17).
- Reviewed Haifa's external interfaces document and left feedback in a GitHub Issue.
**Hours:** 7
**Problems:** Ensuring the traceability matrix correctly linked the requirements to both the design and test phases, especially distinguishing between internal processes and external system calls.
**Next:** Finalize the remaining requirements sections for the SRS and prepare for the W07 tasks.

### W07
**What I did:**
- Fixed Issue #22 from Yasmine's review: updated the examples in `requirements_conventions.md` to use precise terminology from the glossary (NFR-01, IR-01, BR-01) and changed NFR-06 to "3 clicks or fewer" in `nfrs.md`.
- Updated `SRS.md`: integrated NFRs into sections 3.4 (Performance), 3.7 (Standards) and 3.8 (System Attributes), ensuring consistency with `nfrs.md` (using "shall").
- Completed the Verification table (§4) in the SRS for FR-01 to FR-59, NFRs, IRs and BRs, and updated the traceability reference in §5.2.
- Expanded the Traceability Matrix in `requirements_conventions.md` to cover all 5 use cases, mapping FR-20 to FR-29 (UC2), FR-30 to FR-39 (UC3), FR-40 to FR-49 (UC4) and FR-50 to FR-59 (UC5) to their respective test cases.
- Created the `docs/design/operation_contracts.md` for UC1 (makeNewSale, enterItem, endSale, makePayment) strictly following the UPM format: postconditions only describe state changes, added the "Responsibilities" field, and aligned class names and attributes with Borja's domain model (e.g., using `TenderType`).
**Hours:** 8
**Problems:** Adapting the operation contracts to the strict UPM format (where postconditions only describe state changes and not UI actions) required careful rewriting. Also, keeping all NFR texts completely identical across `nfrs.md` and `SRS.md`.
**Next:** Support the team in finalizing SRS v1.0 and start preparing for the architecture and design phase (W11).

### W08
**What I did:** 
- Consolidated the Team E review (merged 26 findings from 4 reviewers) and published them in the bhsei/26E repository.
- Responded to 7 cross-team review findings (Teams B and C) with decisions (Accepted/Partially accepted).
- Updated the SRS v1.1: split NFR-08 (PINs and encryption), added NFR-20, added measurement conditions to NFR-01/02/03/05/09, and added §1.6 Writing rules.
- Aligned the informative documents (`nfrs.md`, `quality_goals.md`, `requirements_conventions.md`) with the SRS.
- Wrote operation contracts for UC2 and UC3.
**Hours:** 8
**Problems:** Ensuring the NFR texts were completely identical across all documents without breaking the numbering used by other teammates.
**Next:** Start the architecture design (W09) and update UC4/UC5 contracts.

### W09
**What I did:** 
- Wrote the operation contracts for UC4 (Start Up / Close Session) and UC5 (Return Rental), contracts 16 to 28. Updated Contract 4 (`makePayment`) and Contract 9 (`approveCashRefund`) to cover rental returns.
- Added Contract 29 (`confirmSessionReview`) for the store manager's review of flagged sessions (FR-74, FR-75).
- Updated `architecture.md`: wrote §5 Correspondences (mapping views to views, and requirements to components) and defined decision record AD-09 (Security of card data and PINs).
- Reviewed Borja's Data View (§4.5) and published a GitHub Issue with 2 findings about local/store database synchronization.
- Resolved peer review feedback: applied Alfonso's Issue #56, Haifa's rename (`CatalogSourceAdapter`), and Borja's domain model alignments (added `pin` to Contract 9, fixed Contract 8 flow, updated Contracts 26-28 with `refundTotal` and `Employee` associations).
- Checked Team E's repository to verify their SRS revision (still pending, they haven't uploaded v1.5).
**Hours:** 9
**Problems:** Aligning the operation contracts with the updated domain model and ensuring the architectural components matched the system interfaces without causing merge conflicts while everyone edited the same files.
**Next:** Prepare for the W10 User Interface Design and continue with the design increment.

### W10
**What I did:** 
- Created the UI Class Diagram (`ui_classes.puml` and `.png`) with 22 classes (15 screens/dialogs and 6 controllers) for the User Interface Design.
- Wrote Section 4 of `ui_design.md`, detailing the class diagram and mapping all usability NFRs (NFR-05, NFR-06, NFR-13 to NFR-18) to specific UI elements and rules.
- Applied peer review feedback from Yasmine (added M-05, M-06, updated D-01) and Avni (added `cancelSale()` and `getAvailableTenders()` to S-05).
- Reviewed Avni's work (A4 Navigation sequence diagram and AD-08) for Part D, creating a GitHub Issue with 2 findings (both accepted and fixed).
- Checked the Team E's new SRS v1.5 (pending task from W09) and confirmed they applied our corrections, allowing the W09 review to be officially closed.
**Hours:** 8
**Problems:** Ensuring the PlantUML code rendered correctly due to its large size (had to use an alternative online renderer).
**Next:** Prepare for the W11 design milestone and the detailed design diagrams.

### W11
**What I did:** 
- A4: Designed the Design Sequence Diagrams (DSD) for UC4 (startUp, logIn, enterOpeningCash, closeSession, and confirmSessionReview) using PlantUML.
- Applied peer review feedback from Borja, Alfonso, and Yasmine: updated diagrams to use only interfaces (no stubs), moved catalog import to the background thread, enforced the Creator pattern for sessions, and handled the NOT_TO_REVIEW edge case.
- Updated analysis models: edited Contracts 16, 17, and 29, and updated the traceability matrix up to FR-77.
- Updated `ui_design.md` §4 and `ui_classes` to move `reprintReceipt` to `SessionController` and add pending refunds/printer status to S-02.
- Part C: Reviewed Haifa's UC5 DSDs and published findings in a GitHub Issue. Replied to Issue #63 (Borja) and Issue #65 (Haifa).
- Part D: Sent Alfonso the Increment 2 summary for the final design milestone presentation.
**Hours:** 10
**Problems:** Ensuring the diagrams matched the exact method names in Borja's design class diagram and managing the numerous asynchronous background tasks in the start-up sequence.
**Next:** Prepare for the W12 cross-team reviews and the final design milestone freeze.

### W12
**What I did:** 
- Part B: Reviewed Team B's SAD v1.0 (§3.1 and §3.2) and consolidated the findings from Alfonso, Avni, and Borja into `reviews/W12/review_team_B.md`, publishing the Issue in `bhsei/26B`.
- Part C: Replied to all review findings from Teams E and F (Issues #70 and #71) assigned to my documents (contracts and UI classes). All replies were "Accepted".
- Updated `operation_contracts.md` to v1.1: added Contracts 30 to 37 (checkRefundStatus, overridePrice, removeItem, cancels), added default tax fallback to Contracts 3 and 15, updated Contract 9 (refund_status table), Contract 14 (lineNumber), Contract 16 (import and holds), Contract 17 (login age), and Contract 28 (open lines). Closed open points 3-7.
- Updated `ui_classes.puml` and `.png`: added `lineNumber` to `selectRentalPeriod`, manager parameters to `listSessionsToReview`, and the S-06 → S-02 navigation.
**Hours:** 8
**Problems:** Aligning Contract 9 with Alfonso's new `refund_status` table (moving approval data from the Refund row) while ensuring all state-changing operations had their own contract numbers.
**Next:** Prepare for the W13 final design milestone freeze and the final presentation.

### W13
**What I did:** 
- Configured the local environment with JDK 17 and Maven to compile and run the project.
- Implemented the UC4 main success scenario (Start Up, login, opening cash, close session, session review) following the DSDs and Contracts 16-21 and 29.
- Wrote 90+ unit tests for UC4, achieving full coverage of the main scenario and business rules.
- Collaborated with Borja to fix a mismatch in Contract 29: added `NOT_FOUND` to the `SessionLookup` enum and handled the 404 error in `ManagerHandler`, adding new unit tests (TC-UC4-58).
- Implemented background jobs as requested by Alfonso and Borja: created `StoreSyncJob` (using `scheduleWithFixedDelay` for store sync and accounting queues) and updated `AccountingSender` with a custom retry backoff for `NOT_AVAILABLE` and blocking logic for `REJECTED` records to prevent queue blockages.
- Updated the Test Plan (`test_plan.md`) with UC4 test cases, traceability, and marked the tests as "Pass" after running `mvn test` locally (455 tests passing).
**Hours:** 12
**Problems:** Setting up Maven on Windows required fixing environment variables. Resolving the enum mismatch for `NOT_FOUND` required coordination with Borja. Implementing the background jobs required careful attention to thread safety and avoiding timer duplication.
**Next:** Implement alternative flows and error handling for UC4 in W14, and start integration tests.

### W14
**What I did:**
- Implemented the W14 UC4 operations: the 12 ManagerHandler operations of section 3.6 and the 4 SessionHandler operations (getSystemStatus, listPendingRefunds, reprintReceipt, reprintLastReceipt).
- Designed the SystemStatusBoard: an in-memory snapshot that each adapter (Accounting, HR, Payment, Tax) and StoreSyncJob update on every call through a TimedCall wrapper, so getSystemStatus reads the last call of each external system and of the store database without blocking (NFR-15, NFR-02). I chose a read-only board filled by the callers instead of polling, so the menu never waits for a slow external system.
- Added SessionController (10 routes, sections 3.1 and 3.8) and ManagerController (12 routes, section 3.6), with NotApprovedException mapped to 403 in ApiErrors.
- Added the kind field to PendingRefund (RETURN / RENTAL_RETURN) and returned it in GET /api/refunds as section 3.8 asks; added FlaggedProducts and CatalogImportResult.
- Updated test plan v0.1.11 (section 5.1.3, TC-UC4-110 to 192, TC-API-40 to 48 and 60 to 70, traceability 6.4.1) and set the W14 cases to Pass after the full local mvn test.
- Ran the full local mvn test before pushing: 565 tests, 0 failures, 48 skipped (the PostgreSQL integration tests).

**Design questions I raised with the team:**
- Pagination (limit/offset) on the manager lists, and the return types FlaggedProducts and CatalogImportResult. Alfonso confirmed they are in section 3.6 and asked Borja to add them to the DCD.
- Adding kind to PendingRefund so S-02 can open S-07 or S-09 with the return transaction ID without any mapping. Yasmine confirmed the exact strings RETURN and RENTAL_RETURN, the same ones ReturnHandler and RentalReturnHandler already check.
- POST /api/sessions returning 201 with the cashier name and no session ID, because the ID is created in enterOpeningCash (Contract 17), and POST /api/startup only reading the result that PosApplication already ran.
- The accounting warning limit: I did not want a hardcoded constant, so I moved it to Settings.accountingWarningAge() (key accounting_warning_hours, default 1 hour), as FR-76 says ("a time set in the configuration").
- removeHold with audit: StoreDatabaseSync has no operation that removes a hold with who and why, so those go to the EventLog only; I asked Borja whether he wants an audit operation (still open).
- CONFLICT_NOT_OPEN (409) for a conflict that does not exist or is already resolved, because StoreResult has no NOT_FOUND; Borja's explicit answer is still pending.

**Hours:** 12
**Problems:** Validating the routes with real Javalin locally instead of only against the unit fakes, and keeping the manager list signatures consistent with the contracts while adding pagination. The full mvn test ended green (565 tests, 0 failures, 48 skipped for PostgreSQL).
**Next:** Close the storage gaps (removeHold audit, CONFLICT_NOT_OPEN semantics), run the integration tests on a machine with PostgreSQL, and start the W15 tasks.

### W15
**What I did:**
- Fixed the `removeHold` defect: `findOpenRentalOfItem` only checks other registers, so R01 could remove a hold on an item rented by R01 itself. `ManagerHandler` now checks the local item status and returns 409 if RENTED (TC-UC4-163).
- Added PostgreSQL integration tests for manager operations: `ManagerHandlerWithStoreTest` (TC-UC4-195 to 200), run by Haifa with PostgreSQL 16: 6 tests, 0 failures, 0 skipped.
- Closed Issue #73 (Contract 29 / `SessionLookup.NOT_FOUND`).
- Fixed Issue #78 (`GET /api/refunds` did not list `NEEDS_APPROVAL` refunds): added `status=PENDING|NEEDS_APPROVAL` (default PENDING, other -> 400), each item includes status; updated §3.8; tests TC-UC4-164, TC-UC4-212 and TC-API-47. Renumbered the case to TC-UC4-212 to avoid collision with UC5 cases 201-211.
- Recorded TC-UC4-100 to 109 results from section 4.3 (Yasmine/Haifa): 106 and 107 Pass; 100, 101, 109 Partly; 102-105, 108 Not run with automated coverage.
- Confirmed storage gaps (`removeHold` audit, `CONFLICT_NOT_OPEN`) need no code change; documented as reviewed and accepted.
- Wrote section 3.4 and contributed to D-6, D-7 and D-8 in `docs/testing/test_report.md`; aligned `system_interfaces.md` §3.1 for confirm-close.
**Hours:** 10
**Problems:** PostgreSQL tests could not be run on my laptop; Haifa ran them with PostgreSQL 16. The 400 for a bare number was fixed by Alfonso in ApiJson (D-8, TC-API-02). confirm-close wording aligned in §3.1. #78 remains open until Haifa's menu uses NEEDS_APPROVAL.
**Next:** Close remaining defects from the acceptance run, close #78 after Haifa's menu update, and prepare W16 release notes and final pitch.

### W16
**What I did:**
- Wrote section 3.2 of the release notes (`docs/release/release_notes.md`): install and run with the PostgreSQL store database, including scripts (`store_schema.sql`, `store_permissions.sql`, `demo_data_store.sql`) and `-Dpos.storeDatabase.user=pos_register` as noted by Borja.
- Installed PostgreSQL 16 locally and verified section 3.2 end to end: created `newera`, loaded the three SQL scripts, set the password of `pos_register`, started the POS with `-Dpos.storeDatabase.user=pos_register` and confirmed that the menu (S-02) shows the store database as online.
- Prepared security and privacy points for the pitch: 8 defensible points with evidence from code/tests and 3 things not to say (no field encryption yet for stored payment data / NFR-20, stubs simulate external systems, SQLite not encrypted). Proposed NFR-20 row for known limitations §5.
- Reviewed and closed old review Issues (#50, #70, #71, and Team C #25-#49 without #32 after confirmation).
- Coordinated D-9 with Borja: confirmed that cancelling a left-open sale/rental must also void an open card authorization (IR-15) and asked for test coverage.
**Hours:** 12
**Problems:** -
**Next:** Pitch rehearsal on 29 Dec 20:00 and product launch on 30 Dec; support the security/privacy points in the pitch.