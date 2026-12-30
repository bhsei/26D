# Individual Work Log – Alfonso Pinto

**Team:** D · **Project:** NewEra POS · **Role:** Project lead · Requirements engineer

---

## W01
- **What I did:** Proposed NewEra POS, the point-of-sale case study I already know from my previous Software Engineering course at UPM. Prepared the project proposal slides and collected the team's backgrounds and strengths.
- **Hours:** 0
- **Problems:** None.
- **Next:** Set up the team repository.

## W02
- **What I did:** Set up the repository following the course GitHub guide: folder structure, README, Gantt schedule and the W01 team work log.
- **Hours:** 0
- **Problems:** The guide explains how to commit but not what content is expected each week.
- **Next:** Follow the course topics to decide the next documents.

## W03
- **What I did:** Holiday week, no project work.
- **Problems:** None.
- **Next:** Restart with the next course topic.

## W04
- **What I did:** Coordinated the team's reply to the teacher about the missing GitHub updates. Studied the software process models topic and compared the models for our project.
- **Hours:** Few
- **Problems:** We had misunderstood the presentation schedule and what had to be uploaded every week.
- **Next:** Prepare the first progress presentation.

## W05
- **What I did:** Prepared and presented the W05 progress report (process model decision, life cycle, roles). Wrote the process model document and the project plan. Organised the catch-up work and the W06 tasks for the team (`plans/task_plan_W05-W06.md`).
- **Hours:** 2 hours in class.
- **Problems:** The repository was behind the course schedule, so a catch-up plan was needed.
- **Next:** Start the SRS (W06).

## W06
- **What I did:** Created the SRS following ISO/IEC/IEEE 29148: sections 1 (Introduction) and 2 (References), links to the team's W06 requirement documents, and the team decisions on actors (Customer as stakeholder), payment methods (cash, credit card, check) and the new use case UC5 Return Rental. Wrote UC1 Process Sale as a fully dressed use case and derived the functional requirements FR-01 to FR-17. Reviewed Borja's use case model in a GitHub Issue (#16) and fixed the review of my SRS (#19) in SRS v0.2. Prepared the W06 report slides. Organised extra tasks for the team (UI prototype, sequence diagram, NFRs and traceability, acceptance criteria).
- **Hours:** 4.5
- **Problems:** The teacher asked for more depth after W05, so the team added extra tasks focused on UC1 end to end.
- **Next:** Prepare the W06 report slides; W07 fully dressed use cases and SRS v1.0.

## W07
- **What I did:** Planned W07 (`plans/task_plan_W07.md`): close W06, SRS v1.0 tasks for each member and the start of increment 2 (design). Wrote UC5 Return Rental as a fully dressed use case with FR-50 to FR-59. Integrated SRS v0.9: §1 aligned with the rest of the document, verification of IR-11 to IR-14, NFR-13 to NFR-18, DR and DC in §4, and the cross-cutting open questions in §5.3. Fixed review #23 (UC1 ext. 4b1, 6a, 11c and \*b, FR-18 and FR-19, priority rule, UC5 damaged item, card payment retry) and the SRS findings of review #24 (DR-08, DR-11, NFR-08, NFR-19), and released SRS v1.0. Reviewed the work of the team and coordinated the fixes. Started increment 2 with the architecture drivers (`docs/design/architecture_drivers.md`: functional drivers, utility tree, trade-offs and constraints). Prepared the W07 report slides.
- **Hours:** 5.5
- **Problems:** The SRS v0.9 integration was late, so the reviews were done on the draft. Some fixes arrived after the 12:00 deadline for v1.0, and there were merge commits in `main` again.
- **Next:** Close issues #23 and #24. In W08, plan increment 2: architecture decisions AD-01 to AD-10 from the priority drivers, and the system interfaces (step 2 of the architecture process).

## W08
- **What I did:** Planned W08 (`plans/task_plan_W08.md`) and updated it when the review groups changed (we review Teams E and F, Teams B and C review us). Reviewed chapter 5 (UC-01 to UC-10) and chapters 7 to 12 of Team E's SRS and added my findings to `reviews/W08/review_team_E.md`. Triaged the 45 findings received from Teams B and C (`reviews/W08/feedback_received.md`): severity in our scale, proposed decision and owner for each one. Answered my 12 findings and checked that every finding had a reply by Tue 3 Nov; filled in row D of the statistics form (B: 21 findings, 13 accepted, 7 partially, 1 rejected; C: 24 findings, 19 accepted, 5 partially). Applied my changes in the SRS: catalog from the back-office (§1.2, §1.5, IR-17), void after a crash and card reader error in UC1, refund rules for damaged items and card refunds with no answer in UC5, FR-68 to FR-73, and owners and decision dates in §5.3. Integrated SRS v1.1 (version history, status, FR-29 and FR-39 use the common receipt FR-71). Prepared the W08 report slides.
- **Hours:** 4
- **Problems:** My first new FRs used FR-60 to FR-65, the same IDs as Avni's, because I added them before pulling; I renumbered them to FR-68 to FR-73 on the latest version. Some local changes were lost when the IDE pulled and discarded them, so I added them again.
- **Next:** Write the system interfaces (step 2 of the architecture process, C1), close the open questions of §5.3 that are mine before W11, and follow the pending items of the revision plan (state diagrams, SSDs of UC4 and UC5, compound FRs for v1.2).

## W09
- **What I did:** Planned W09 (`plans/task_plan_W09.md`): architecture views, the W08 revision items and the new rules for answering reviews (no rejected or partially accepted findings). Wrote the system interfaces (`docs/design/system_interfaces.md`, step 2 of the architecture process): the system API from the SSDs and the contracts, the Java interfaces of the adapters and the devices, and the protocol with the stubs; aligned it with Borja's SSDs of UC4 and UC5 and fixed the 8 findings of Yasmine's review (#55) in v0.3. Updated `architecture_drivers.md` to v0.2 (SRS v1.1, C-09 shared store database, C-08 decided). Decided open questions 3 and 7 of the SRS (one tender per sale or rental, BR-18; no discounts or promotions) and the glossary. Reviewed the correspondences and AD-09 (Josué), the context and interaction views (Yasmine) and the consistency of `architecture.md` (#56, 6 findings). Integrated SRS v1.2 and updated the README.
- **Hours:** 5
- **Problems:** Several people edited `architecture.md` and the SRS on the same days, so I had to pull again before pushing. Borja's SSDs of UC4 and UC5 came after my first version of the interfaces, so I changed my operation names to match his.
- **Next:** W10 User Interface Design, and AD-05 and AD-06 (storage and the Accounting queue) with Borja, so that the storage interfaces can be added to `system_interfaces.md` before the design milestone (W11).

## W10
- **What I did:** Planned W10 (`plans/task_plan_W10.md`) and the design milestone of W11 (`plans/design_milestone_W11.md`). Wrote the storage interfaces of `system_interfaces.md` (§4.3) from AD-05 and AD-06, the system status and the list of pending card refunds (§3.8), the names of the store manager operations and the table of the screens and their requests (§3.9), and fixed the 10 findings of Yasmine's review (#60) and the changes of the data model v0.2 in v0.5. Added FR-76 and FR-77 to the SRS and integrated SRS v1.3. Reviewed the UI class diagram and the consistency of `ui_design.md`. Updated the README and prepared the W10 report slides.
- **Hours:** 7
- **Problems:** My storage interfaces were late: I wrote them on Monday instead of Sunday, so Yasmine's review and my fixes were squeezed into two days. The data model changed after the review of AD-05 (#59), so the interfaces had to follow it.
- **Next:** W11 design milestone: design sequence diagrams of UC1, the integration of `detailed_design.md`, and every design document at v1.0 by Tue 24 Nov.

## W11
- **What I did:** Planned W11 (`plans/task_plan_W11.md`): owners of the design sequence diagrams, the documents at v1.0 and the internal reviews. Drew the design sequence diagrams of UC1 (makeNewSale and enterItem, endSale, makePayment; contracts 1 to 4) and fixed the 4 findings of Haifa's review (#64). Started `docs/design/detailed_design.md` and brought it to v1.0 with the sections of the other owners. Kept `system_interfaces.md` aligned with the diagrams and the design class diagram (v0.6 to v1.0: catalog import at start-up, customers and open rentals, store database answers) and fixed the 5 findings of Haifa's review (#65). Reviewed Borja's design class diagram and state diagrams (#69, 8 findings). SRS v1.4 (question 5, DR-02). Collected the increment 2 summaries of the team, updated the README and prepared the W11 report.
- **Hours:** 9
- **Problems:** Many diagrams changed on the same two days, so `system_interfaces.md` had to follow them several times (v0.6, v0.7, v0.8). I checked every interface call of the diagrams against the document before v1.0. Two pulls conflicted with other commits on `detailed_design.md` and had to be merged by hand.
- **Next:** W12: cross-team reviews of the design and the fixes of the findings we receive.

## W12
- **What I did:** Planned W12 (`plans/task_plan_W12.md`) and wrote the entry document of our design for the other teams (`docs/design/design_specification.md`); brought `architecture_drivers.md` to v1.0. Reviewed Team E (ch. 9, 15–20, 23, appendix B; 7 findings) and, after the correction of the review pairs, Team B (§3.3, §3.6 and §4 of their SAD; 7 findings). Grouped the 24 findings received from Teams E (#70) and F (#71) into 16 problems with one owner each (`reviews/W12/feedback_received.md`), answered mine (E-3, E-10, F-1) and changed `system_interfaces.md` (refund results, `checkRefundStatus` as POST, rental conflicts, holds, resend of a refused Accounting record, maximum age of the local employee list) and `architecture_drivers.md` (QA-09, QA-16) to v1.1. Set `detailed_design.md` and `design_specification.md` to v1.1, filled in the statistics form and prepared the W12 report slides and script.
- **Hours:** 8
- **Problems:** I planned the review with the pairs of W08 without checking the statistics form, so we first reviewed Teams E and F; the review of B and C was posted one day late. Several owners changed the same rules (refund states, holds) on the same evening, so names had to be agreed in the group chat before pushing.
- **Next:** W13: check the revised documents of B and C (statistics form) and start increment 3, implementation.

## W13
- **What I did:** Planned W13 (`plans/task_plan_W13.md`) and fixed the web framework and the build tool of AD-03 (Javalin, Maven, JUnit 5; `architecture.md` v1.2). Set up the code base: Maven project, the packages of the logical view and the classes of the design class diagram with their methods, and the setup guide `src/README.md`. Wrote UC1 Process Sale following my design sequence diagrams: `Sale`, `SaleLineItem`, the common part of `Transaction` (payment, receipt, Accounting record), the payments, `PaymentMethods` with the cash, card and check methods (AD-08, shared with UC3 and UC5) and `SaleHandler` (contracts 1 to 4 and 31 to 33), with 34 unit tests and the UC1 cases in the test plan (§5.2). UC5 Return Rental was not assigned in the W13 plan, so I wrote its main success scenario too (`RentalReturn`, `RentalReturnHandler`, the open lines of `Rental`, `Item.markReturned`; contracts 22, 23, 26, 27, 28 and 35) with 15 unit tests (§5.4); Haifa reviews it against her DSDs in W14. Collected the ranking of Teams B, C, E and F for the instructor.
- **Hours:** 7
- **Problems:** The skeleton was ready on Monday instead of Friday, so the others started coding later. I forgot to give UC5 an owner in the W13 plan. Some classes are shared by several use cases (`Transaction`, `ProductDescription`, the payment methods), so I added small methods that are not in the design class diagram yet (`Sale.removeLineItem`, `Sale.line`, `ProductDescription.reduceStock`, `RentalReturn.setRentalLine(rental, line)`); they go into the DCD in W14.
- **Next:** W14: the extensions of UC1 and UC5 (5b, 7b, card refund), the SaleController and RentalReturnController routes and the acceptance tests AC-01 to AC-05.

## W14
- **What I did:** Planned W14 (`plans/task_plan_W14.md`). Added Jackson to the pom and wired `PosApplication`: adapters, repositories, handlers, the six controllers and the background jobs, with a `stop()` that closes the database; the handlers of a cashier session are reached through `SessionScoped`, so the API answers 409 without an open session. Wrote the API helpers shared by every controller (`ApiErrors`, `ApiException`, `ApiJson`, `PaymentAnswer`), `SaleController` (8 routes and `/api/tenders`) and `RentalReturnController` (12 routes). Finished UC5: extensions 5b (`findRentalsOfCustomer`, `selectRental`) and 7b (payment of the amount still due), the approval of a cash refund and the status of a pending card refund, with `Refund.approve` and the refund rows of `TransactionRepository`. Added the demo data (`-Dpos.demo=true`), the GitHub Actions workflow that runs `mvn test` with a PostgreSQL service, and how to run the POS in the README. Answered Haifa's review of UC5 (#75) and fixed the bug she found in 5b (TC-UC5-26). Updated `system_interfaces.md` to v1.2 and v1.3 after the questions of Josué and Yasmine (login without a session ID, `accounting_warning_hours`, pending refund mode of S-07 and S-09). Prepared the W14 report slides and script.
- **Hours:** 10
- **Problems:** The rentals of a customer made at another register were never listed in 5b: the fake store database of my tests always answered an empty list, so only Haifa's review found it. Some details of the JSON of the routes (login, catalog import, pending refunds) were only decided while the controllers were being written, so several questions arrived on the last two days.
- **Next:** W15: the acceptance run AC-01 to AC-05 with Avni, the last screens on the API with Haifa (login, menu, close session, manager), the receipt number of the original sale on the return receipt (FR-29) with Yasmine, and the test report.

## W15
- **What I did:** Planned W15 (`plans/task_plan_W15.md`). Set up the test report (`docs/testing/test_report.md`) with an owner for each section, and wrote the summary, the test environment and the UC1 results (32 cases, all Pass). Reviewed Yasmine's FR-29 change (receipt number of the original sale on the return receipt, TC-UC2-53) and Josué's fix of #78 (`GET /api/refunds` with `NEEDS_APPROVAL`), and ran the whole suite on `main` after each one. Fixed D-8, found by Yasmine: the system API read an amount sent as a bare number as euros; `ApiJson` now answers 400, checked in TC-API-02. Answered the questions of the team on FR-29, the refused refunds, the acceptance cases TC-UC4-100 to TC-UC4-109, the amounts of the API and the answer of confirm-close. Prepared the W15 report slides and script, with the software maintenance of W14.
- **Hours:** 8
- **Problems:** The system API cases of UC1 (TC-API-01 to TC-API-04) are in the tests but not in the tables of the test plan. Several acceptance cases of UC4 cannot be run by hand, because the stubs can be set to "no answer" or to a delay only in test code.
- **Next:** W16: the release notes and the investment pitch, and the final presentation on Wed 30 Dec.

## W16
- **What I did:** Planned W16 (`plans/task_plan_W16.md`). Set up the release notes (`docs/release/release_notes.md`) with an owner for each section, and wrote the summary, what is in the release, how to run the demo and the versions of the documents. Wrote the investment pitch (`docs/release/investment_pitch.md`) and its slides: the story, the opening video of the store scene (`opening_scene.mp4`), the demo with the videos of Yasmine and Haifa, and the script with the time of each part. Put in the pitch the competitors checked by Avni and the security points of Josué, after checking them in the code. Checked that the fix of D-9 also voids an open card authorization. Prepared the contribution rate of each member and the W16 team work log.
- **Hours:** 10
- **Problems:** The old review Issues of Group C (#23, #26 to #31, #33 to #48) are still open on GitHub.
- **Next:** Product launch and investment pitch in class on Wed 30 Dec.
