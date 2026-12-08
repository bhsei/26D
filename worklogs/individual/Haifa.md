# Individual Work Log – Haifa Chkoundali

**Team:** D · **Project:** NewEra POS · **Role:** Developer · Integration and coding practices

---

## W01
- **What I did:** Looked for possible project ideas with the team and compared them. Helped check that the NewEra POS case was feasible (actors, use cases, external systems) and prepared my part of the proposal slides.
- **Hours:** 2
- **Problems:** We had several ideas and needed time to agree on one.
- **Next:** Learn how the course expects the repository to be organised.

## W02
- **What I did:** Went through the course GitHub guide and the repository structure, and noted which rules we should follow as a team (commit format, one document per commit).
- **Hours:** 1.5
- **Problems:** The guide explains how to commit but not what to deliver each week.
- **Next:** Propose common working rules for the repository.

## W03
- **What I did:** Holiday week, no project work.
- **Problems:** None.
- **Next:** Restart with the next course topic.

## W04
- **What I did:** Read the teacher's message about the missing GitHub updates and gave my input for the team's reply. Checked which documents were still missing from the repository.
- **Hours:** 1
- **Problems:** The team had misunderstood when we had to present and what had to be uploaded.
- **Next:** Help prepare the W05 presentation and plan regular repository updates.

## W05
- **What I did:** Took part in the process model discussion (we chose iterative-incremental). Wrote the contributing rules (`CONTRIBUTING.md`): Git workflow, commit format, file naming, branches and how to review documents with GitHub Issues. Linked them from the README.
- **Hours:** 3
- **Problems:** Our existing commits did not all follow the same message format.
- **Next:** Work on the external interfaces of the POS for the SRS.

## W06
- **What I did:** Wrote the external interfaces inventory (`docs/requirements/external_interfaces.md`). For the Payment Service, Tax Calculator, Accounting System and HR System it describes the data sent and received, the timing and the fallback when the system is down, plus a first draft of IR-01 to IR-10. Reviewed Avni's glossary and business rules against the proposal and the course domain model, and posted 6 findings in issue #17. Added the UI prototype to the repository (`docs/design/prototype/`) and a simulated barcode scanner to it: a Scan button on the Sale, Rental, Return and Return rental screens opens a scanner window where the cashier "scans" an example item, serial number or receipt, including an unknown barcode to show the error case (BR-11 for items that cannot be rented).
- **Hours:** 6
- **Problems:** I have not been able to check the full case study yet, so some details of the external systems are still open questions.
- **Next:** Follow up on Avni's answers to issue #17, answer Josué's review of my document and support the fully dressed use cases in W07.

## W07
- **What I did:** Fixed Josué's review of the external interfaces (#14) and closed it: timeouts for the external systems, what happens when the connection drops during a card payment, who can change the default tax rate, refresh of the HR local copy, and a proposal for the rental deposit (external_interfaces.md v0.2). Fixed the UI prototype with Yasmine (empty Deposit row, check payments authorized by the Payment Service, "Payment Service" label, example values, SN-2002-05) and wrote `docs/design/ui_prototype.md` (how to open it, demo data, which UC/FR each screen covers). Added my student ID to the README (#15). Wrote my SRS sections: hardware interfaces (§3.1.2, IR-11 to IR-14), software interfaces with the final IR-01 to IR-10 (§3.1.3) and design constraints (§3.6, DC-01 to DC-08). Reviewed SRS v0.9 sections 3.3 to 5 and posted 8 findings in issue #24. Started increment 2 with the architecture document skeleton (`docs/design/architecture.md`, ISO/IEC/IEEE 42010 structure and a first list of architecture decisions AD-01 to AD-10).
- **Hours:** 7
- **Problems:** None.
- **Next:** Fix the findings on my sections before SRS v1.0, tell Avni to update BR-02 (default tax rate changed only by a store manager), and fill in the architecture decisions in W08–W09.

## W08
- **What I did:** Reviewed sections 3.2 to 3.5, chapters 5–6 and appendix A of Team F's SRS v0.3 and wrote 6 findings. As consolidator for Team F, merged them with Yasmine's 8 findings, dropped my H2 (same problem as her Y2) and posted the 13 findings in bhsei/26F issue #6 on Monday before 12:00. Answered the 6 findings from Teams B and C on my sections (B-D08 in #50, #25, #29, #35, #38, #43): 4 accepted, 2 partially accepted. Then changed my SRS sections (§3.1.2–3.1.3) in 5 commits, one per finding: the cash drawer also opens for the opening and closing count (IR-14), a payment retry keeps the same transaction ID (IR-02), a new IR-15 voids an authorization left open after a crash, and the "tax to be corrected" flag goes to the Accounting System, where the tax is corrected (IR-05, IR-06). Records for the Accounting System are now sent in the background, so the receipt never waits for it. The IR priorities follow the §3.2.6 rule (IR-01 split, new IR-16 for checks). Added a limitations note to `ui_prototype.md`: the login does not check the PIN (#25). Started the architecture decisions in `architecture.md` with options and a first proposal for AD-01 to AD-03: a layered architecture with one adapter per external system, a local web application on each register, and Java with HTML/JS screens (Python as fallback).
- **Hours:** 7
- **Problems:** Several of us edited SRS.md on the same day, and Alfonso added IR-17 to the table I was changing. I pulled before every commit, so there was no conflict.
- **Next:** Confirm AD-01 to AD-03 with the team in W09, check Team F's revised SRS (column H of the statistics form), then AD-04 to AD-10 and the views.

## W09
- **What I did:** Set AD-01 to AD-03 to Accepted after the team agreed (AD-03 Java, without the Python fallback). Wrote the logical view of `architecture.md` (§4.2): the three layers with their packages and main classes, the rules between the layers, and a package diagram in PlantUML (`assets/architecture_logical.puml` and `.png`). Wrote the decision records AD-04 (one adapter per external system) and AD-07 (the adapter applies the timeout, the handler decides the fallback). Decided open questions 2 and 4 of SRS §5.3: the card deposit is charged and refunded, not held, and there is no offline card authorization; closed the matching open points in `external_interfaces.md` and `architecture.md`. Reviewed Avni's deployment view and AD-10 (#51, 5 findings, all fixed). Answered Borja's 10 findings on my part (#53), all accepted, and revised the logical view (one `domain` package, `ManagerApproval` for the manager PIN check, `AccountingSender` for the queue, a placeholder for the store database), AD-04 and AD-07 (late answers of the Payment Service, void after a cancel, timeout for the Accounting System). Updated the inputs of `architecture.md` to SRS v1.1 and DC-09. Checked Team F's SRS v0.4 against our 13 findings: 12 fixed, finding 9 only in the SRS (their README still says there is no administrator role).
- **Hours:** 8
- **Problems:** Five of us wrote sections of `architecture.md` the same weekend, so I pulled right before every commit and kept to my own sections. The first package diagram came out side by side and hard to read, and I had to restructure it before pushing.
- **Next:** Consistency pass of `architecture.md` with Alfonso before the W09 report (NFR-19 has no timeout yet for the Accounting System and the catalog import), fill in Team F's cell in the statistics form, help Borja with AD-05 and AD-06, and start the UI design of W10.

## W10
- **What I did:** Reviewed Borja's AD-05, AD-06 and data model v0.1 and posted 8 findings in #59: pending card refunds have no column, the store database user is unclear, sessions and new customers are never sent to the store database, stock differences can be recorded twice, a hold can stay stuck when the connection drops, open rentals can be deleted after 90 days, `refund.reference` isn't encrypted, and two rows of the decision table don't match their records. Did the consistency pass of `architecture.md` (v0.5) with AD-05, AD-06 and AD-08: header and status, inputs, `StoreDatabaseSync` no longer a placeholder, the `PaymentMethod` classes in the logical view, SQLite and PostgreSQL in the deployment view, correspondences and open issues. Updated the logical diagram to match. Updated the UI prototype (A2) to SRS v1.2 and Yasmine's screen list: the new screens S-03 Close session, D-01 Manager approval and M-01 to M-04, the fallback messages (Payment Service doesn't answer, printer out of paper, default tax rate, card refund not confirmed), the condition of returned items, the late fee with tax, damage confirmed by a store manager, the amount still due, new customers and items on hold at another register. Rewrote `ui_prototype.md` (v0.3) with the screen coverage, the messages, the demo data and the limitations. Answered Avni's 5 findings on the prototype in #61 and fixed them (v0.4): the check no longer asks for an ID document, card and check are paid with one button so a card sale takes 3 clicks, *Other tender* lets the cashier choose, the rental item is entered by serial number, and new customer IDs use the data model format. Then renamed the manager screens to the IDs of ui_design.md §1.4 (M-01 to M-06): M-03 and M-05 are both in *Settings*, and M-06 is the Accounting queue panel. That closed open point 1 of `ui_prototype.md`. Checked Avni's fixes of my review of the deployment view and AD-10 and closed #51. Checked Team F's revised SRS against our findings and filled in their cells in the statistics form.
- **Hours:** 9
- **Problems:** Yasmine pushed the navigation and the message table while I was finishing the prototype, so I changed my message texts to hers before pushing. The decision table rows of AD-05 and AD-06 are also in Borja's review, so I left them to him to avoid editing the same lines.
- **Next:** Draw the design sequence diagram of UC5 (draft by Sun 22 Nov), and agree with Yasmine on the open points of `ui_prototype.md` §8 (pending refunds, the place of the buttons).

## W11
- **What I did:** Drew the three design sequence diagrams of UC5 Return Rental (A5): finding the rental (contracts 22 to 25, rentals of other registers through `StoreDatabaseSync`), condition and late fee (contracts 26 and 27, default tax rate fallback, damage confirmed through `ManagerApproval`) and confirm and refund (contract 28, refund through `PaymentMethod`, card refund fallbacks). After the pull of Monday I aligned them with the rest of the team: the store manager check now uses the same messages as Josué's UC4 diagram, and a pending card refund leaves the rental *Closed, refund pending*, as in Borja's state diagram. Wrote §2.5 of the detailed design with the design choices, the GRASP patterns and the list of new methods for the design class diagram, and checked with Borja that they're all in it. Reviewed Alfonso's UC1 diagrams (#64, 4 findings) and system_interfaces.md v0.6 (#65, 5 findings). Brought `architecture.md` to v1.0 (B1): the logical view and its diagram checked against the design class diagram (line items, `domain.shared`, `SessionRepository`, `SettingsRepository`), new correspondences with the detailed design, inputs updated, and AD-04 to AD-10 accepted after the team confirmed them. Added rejected catalog files to the `EventLog` row (asked by Alfonso). Sent Alfonso my summary of increment 2 and completed my W10 log.
- **Hours:** 9
- **Problems:** The team pushed 46 commits while I was working on UC5, so a few names in my diagrams no longer matched the UC4 diagram and the state diagrams, and I had to fix them before writing §2.5. My first render broke three lines of a diagram, which I fixed in the same commit.
- **Next:** Answer Josué's review of UC5 and `architecture.md` and fix the findings by Tue 24 Nov, check Alfonso's fixes of #64 and #65 and close them, and replace the open 409 in `dsd_uc5_find_rental` once the answer for a store database that is down is decided. Cross-team review of the design in W12.

## W12
- **What I did:** Reviewed Team F's design with Yasmine, consolidated the 15 findings and posted them in `bhsei/26F#10`, before Alfonso corrected the plan on Tue 1 Dec. Then reviewed my chapters of Team C's SAD v1.3 (§3.3 to §3.5, §4 and appendix A, 7 findings): rescue routing against the listing state machine, missing attributes in Table 30, rescued food not counted in the impact, the refund deletion in the impact sync, the 1-minute processing against the 5-minute timeout, two or three deployment profiles, and Table 28 against the access matrix. Consolidated them with Yasmine's 6 findings and posted the 13 in `bhsei/26C#12`. Answered my three findings of #71 (comments 2, 3 and 10), all accepted, and made the changes. In the UC5 diagrams, after a 7b payment the card authorization stays open until the save and `cancelRentalReturn` answers 409 "already paid"; a rental return closes only its own line and the rental closes when no open line is left; a receipt number with several items still out answers "scan the item" (`OpenLineResult`). Updated §2.5 of the detailed design to match, and brought `architecture.md` to v1.1 (Tax Calculator row, number of registers closed in §4.4, manager view of the queue in AD-06). Brought `ui_prototype.md` to v0.5 (E-11, values checked against SRS v1.4).
- **Hours:** 10
- **Problems:** Until Tue 1 Dec 12:07 the plan said we were reviewing Teams E and F, so the Team C review and my replies were done in one day. The first render of the UC5 diagrams was cropped at PlantUML's 4096 px limit, so I rendered them again with a larger limit.
- **Next:** Check that Borja adds `OpenLineResult`, `RentalLineItem.close()` and `Rental.hasOpenLine()` to the design class diagram, that Alfonso adds the two new 409s to `system_interfaces.md` §3.5, and that Josué's Contract 28 matches. In W13, check Team C's revision in the statistics form and start increment 3.

## W13
- **What I did:** Wrote the simulated external systems and their adapters for increment 3. Filled in the value classes of system_interfaces.md §4.1 (`TaxRequest`, `LineTax`, `TaxResult`, `PaymentRequest`, `RefundRequest`, `PaymentResult`, `EmployeeCheck`, `EmployeeEntry`, `EmployeeListResult`). Wrote stubs of the Tax Calculator (8.25 % per line, rounded half up, the rate behind the test data), the Payment Service (a `DECLINE` token is declined, checks have a limit, a retry with the same transaction ID gets the same answer, refunds and voids) and the HR System (test employees E-100 and E-200, an inactive E-300, PINs kept only as a salted hash). Each stub can be made slow or offline for the timeout tests of the test plan. Wrote the three adapters with the timeouts of AD-07 (5 s, 10 s, 5 s): when there is no answer they return `NOT_AVAILABLE` and log the failure in the `EventLog`, without the card token or the PIN. Opened #72 on how the PIN is hashed; Josué used the same method in `EmployeeEntry.pinMatches`, so I closed it. Copied the screens of prototype v0.5 to `src/main/resources/public`, and the POS now serves them at localhost:7070. After Alfonso's feedback, changed `LineTax` to use the line number (the same item can be on two lines; updated three of Avni's tests) and wrote a first `EventLog` that writes to the slf4j log and masks card numbers. 12 commits and 35 unit tests; all 179 tests of the project pass.
- **Hours:** 10 (approximate)
- **Problems:** Maven wasn't installed on my laptop, so I ran the tests with a portable copy. The design doesn't say how the PIN hash is calculated, so the stub and Josué's offline check had to agree on it (#72). The screens still run on the prototype's data in sessionStorage, because no endpoint exists yet apart from `/api/health`.
- **Next:** Write the Accounting System stub once `AccountingRecord` has its fields (TC-UC4-102 and 103 need it), then the Catalog Source stub and the device drivers. Connect the screens to the API as the endpoints arrive, and write the integration tests of the adapters with their stubs in W14.
