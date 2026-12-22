# Individual Work Log – Avni Oflaz

**Team:** D · **Project:** NewEra POS · **Role:** Developer · Testing

---

## W01
- **What I did:** Took part in preparing and presenting the project proposal. 
- **Hours:** **[1]**
- **Problems:** None.
- **Next:** Follow the course topics and help set up the repository.

## W02
- **What I did:** Read the course GitHub guide and the POS case description. 
- **Hours:** **[1]**
- **Problems:** It was not clear what content had to be uploaded each week.
- **Next:** Clarify the weekly deliverables with the team.

## W03
- **What I did:** Nothing. This was a holiday week with no class.
- **Problems:** None.
- **Next:** Resume work after the holiday.

## W04
- **What I did:** Helped write the explanation letter to the teacher about the missed GitHub update and the presentation-order misunderstanding. 
- **Problems:** We had misread the presentation schedule.
- **Next:** Help prepare the first progress presentation.

## W05
- **What I did:** Helped build the W05 progress report slides following the teacher's three-part structure: technical progress, deliverables, and team management.
- **Hours:** **[2]**
- **Problems:** We had little time to prepare.
- **Next:** In W06, write the glossary and business rules list (B8) and the team work log (B10), and review the SRS sections 1–2 (B1).

## W06
- **What I did:**
  - Wrote the team work logs W02–W05 (A7) and my individual log W01–W05 (A9) and pushed them to GitHub.
  - Wrote the glossary and the first business rules list (B8): the domain terms, BR-01 to BR-14 and the open questions for the team, using the terms of the project proposal.
  - Reviewed Alfonso's SRS sections 1–2 in a GitHub Issue (#19), with one comment per finding.
  - Received Haifa's review of the glossary (#17, 5 findings).
  - Presented slides 4 (UC1 Process Sale, main success scenario) and 8 (examples of how requirements are written) in the W06 progress presentation on Wed 21 Oct.
  - Wrote the team work log W06 (B10).
- **Hours:** 6 h
- **Problems:**
  - The project proposal does not contain the store's business rules, so most rules are marked *Proposed* until the team checks them against the full case study.
  - GitHub no longer accepts account passwords for Git, so I had to set up a personal access token to push.
- **Next:** In W07, fix the findings of the glossary review (#17) and update the glossary to match the SRS; write the fully dressed use cases UC3 Process Rental and UC4 Start Up and the acceptance criteria for UC1 in the SRS; and fix the review findings on my sections.

## W07
- **What I did:**
  - Fixed the 5 findings of Haifa's review of the glossary (#17) and published glossary v0.2, updated to match SRS v0.1 (the Payment Service also authorizes checks and card refunds, the Customer is a stakeholder, and UC5 Return Rental was added).
  - Closed the open W06 items: completed my W06 individual log, updated the W06 team log and started the W07 team log.
  - Wrote UC4 Start Up as a fully dressed use case (SRS section 3.2.4) with the functional requirements FR-40 to FR-49.
  - Wrote UC3 Process Rental as a fully dressed use case (SRS section 3.2.3) with the functional requirements FR-30 to FR-39.
  - Wrote the acceptance criteria for UC1 (SRS section 4.1): five Given / When / Then cases, AC-01 to AC-05, linked to the requirements and to the test cases.
  - Fixed the review findings on my sections (#23 and #24): the retry of the card payment in UC3 extension 13b2b, FR-37 and AC-05; the 10 second timeout in AC-05; UC3 extension 4a and FR-31 for an invalid or new customer ID; and glossary v0.3 with 19 new terms. I answered the findings in the review issues.
- **Hours:** 5 h
- **Problems:**
  - UC3 and UC4 depend on details that the case does not give (rental periods, rental fee and deposit amounts, where customers are registered), so I listed them as open issues in each use case.
  - My first insertion of the UC4 requirements went into the verification table instead of the requirements table. I found it when I checked the SRS and moved the rows to section 3.2.6.
  - The SRS changed several times on the last day, so I pulled before every edit to avoid conflicts.
- **Next:** Present SRS v1.0 (Wed 28 Oct) and start Increment 2 (Design) with the tasks of the W08 plan.

## W08
- **What I did:**
  - Reviewed Team E's SRS v1.4 (sections 4.1–4.2 and 4.6–4.10) and wrote 6 findings: unmeasurable words, platforms that are not defined, the Lite Mode specification, the Network Boost measurement, requirements that bundle several behaviours, and the missing locale matrix. Josué consolidated them as findings 14 to 19 of the 26 findings in our review of Team E.
  - Answered the 7 findings from Teams B and C on my sections (Issue #50: B-D04, B-D15, B-D16, B-D17; Issues #26, #27 and #36). I accepted 5 and partially accepted 2, and I gave the same decision to the findings that both teams reported.
  - Applied the changes in the SRS in 10 commits:
    - UC4: the offline login checks the PIN against the local salted hash, also for store manager approvals (ext. 6c, FR-45, FR-46).
    - A new close-session function (section 3.2.4.1, FR-60 to FR-63) with end time, closing cash and difference, so that a shift can end.
    - UC3: the accepted risk of a new customer ID (ext. 4a, BR-12, open question 5 with an owner and a date), the card reader error (13b1a), the retry that reads the card again (13b2b), and FR-37 split into FR-37 and FR-64 to FR-67.
    - Section 3.10 now holds the business rules with their status and lists the requirements that depend on a Proposed rule. The glossary is v0.4 and the companion files are marked as informative.
- **Hours:** 6 h
- **Problems:**
  - All FR numbers from FR-01 to FR-59 were already used, so I took the next free numbers (FR-60 to FR-67) and checked that no FR number is used twice.
  - Several people edited SRS.md at the same time, so I pulled before every change and made separate commits, without merge commits.
  - Teams B and C reported some of the same problems (offline PIN, ending the session), so both answers had to be consistent.
- **Next:** In W09, check the answers of Team E to our review and the SRS v1.1; start Increment 2 (Design) with the tasks of the W09 plan; and answer open question 5 (how customers are identified) before the design is closed (W11).

## W09
- **What I did:**
  - Wrote the deployment view of the architecture document (section 4.4) with a deployment diagram of the register computer, the devices, the store database server, the stubs of the external systems and the network links, and the decision record AD-10 on device access.
  - Decided the open questions 1 and 9 of SRS section 5.3: refund period of 30 days, rental periods of 1, 3 or 7 days, a late fee of one day's rental fee for each day late, no tax on the deposit, and a limit of 5.00 for the cash difference at the end of a session with a review by the store manager. I wrote BR-15 to BR-17, FR-74 and FR-75, updated UC2, UC3, UC4, UC5, section 3.10 and the glossary (v0.5), and corrected FR-60 so that the rental return also blocks the close session.
  - Reviewed Borja's system sequence diagrams of UC4 and UC5 and his state diagrams in Issue #54 (8 findings); he fixed them in the diagrams v0.8 and the domain model v0.6.
  - Answered Haifa's review of the deployment view (5 findings, all accepted): the scanner reaches the POS application through the browser, numbered links in the diagram, a row for the Accounting System, the medium of the catalog file as an open point, and the wording of IR-02.
  - Wrote the team work log W09.
- **Hours:** 7 h
- **Problems:**
  - The labels of my first deployment diagram were far from their arrows; after the review I redrew it with numbered links and a table.
  - The case does not give values for the open questions, so I chose them as proposals and the rules stay Proposed until the full case study is checked.
  - Several people edited the SRS and the architecture document at the same time, so I pulled before every change and made separate commits, without merge commits.
- **Next:** In W10, take my part of the user interface design from the W10 plan, check the architecture decisions AD-05 and AD-06 for my deployment view, and answer open question 5 (how customers are identified) before the design milestone in W11.

## W10
- **What I did:**
  - Drew the navigation sequence diagram of UC1 Process Sale (`ui_design.md` §5): one diagram for the main scenario (menu, sale, payment and receipt screens and `SaleController`) and one for *Card payment not available*, with retry under the same transaction ID, another tender and cancel of the sale. I used the screen names of Yasmine's list and the operations of the system interfaces.
  - Wrote the decision record AD-08 on payment methods in `architecture.md` §6.1: one `PaymentMethod` class for each tender behind a common interface, so that a new payment method needs no change in the sale, return and rental code (NFR-09), and updated the lines of the architecture document that still called AD-08 open.
  - Wrote the first proposal for open question 5 in SRS §5.3: the customer is identified only by the customer ID, which is printed on the rental receipt, and no contact data is stored (DR-18, NFR-12).
  - Answered Josué's review of the sequence diagram and AD-08 (#58, 2 findings, both accepted): the payment screen now cancels the sale itself, and AD-08 names the operation `getAvailableTenders()`.
  - Reviewed Haifa's UI prototype v0.3 in Issue #61 (5 findings).
  - Wrote the team work log W10.
- **Hours:** 7 h
- **Problems:**
  - The sequence diagram was too tall for one image, so I split it into two diagrams, as in the interaction view of the architecture.
  - Yasmine's navigation diagram was not ready when I drew mine, so I listed three open points (where the total is shown, the cancel from the payment screen and the screen after a cancelled sale) to align with it.
  - I posted the review of the prototype one day late, because the prototype was pushed on Monday afternoon.
- **Next:** In W11, draw the design sequence diagrams of UC3 Process Rental (contracts 10 to 15) after Borja's skeleton of the design class diagram, and help decide open question 5.

## W11
- **What I did:**
  - Drew the design sequence diagrams of UC3 Process Rental (`detailed_design.md` §2.3): start of the rental and the customer (contracts 10–12), the item and the rental period with the hold in the store database (13, 14), the total and the cancel (15), and the payment of a rental through `PaymentMethods`, aligned with Alfonso's `makePayment` of UC1. I wrote the GRASP patterns under each diagram and sent the new methods to Borja for the design class diagram.
  - Decided open question 5 in SRS §5.3: the customer is identified only by the customer ID, printed on the rental receipt as text and as a barcode. I updated FR-39, IR-11, UC3 ext. 4a.3 and the glossary (v0.7).
  - Renamed `Item.isAvailable()` to `Item.status()` after Borja's point on the design class diagram.
  - Answered Yasmine's review of my diagrams and question 5 (#66, 7 findings, all accepted): the store database is asked for a new customer, a double scan is refused, the cancel voids a card payment with no answer, and the default tax rate is applied by the `Rental`, as in UC1.
  - Reviewed Yasmine's design sequence diagrams of UC2 and her activity diagrams in Issue #67 (6 findings), and updated AD-08 after finding 4: the handler always uses `get(tenderType)` and the `PaymentMethod` interface.
  - Sent Alfonso the summary of my work in increment 2 and wrote the team work log W11.
- **Hours:** 6 h
- **Problems:**
  - `detailed_design.md` was created only on Monday, so I pushed my diagrams one day after the draft deadline.
  - The payment diagram had to be changed to follow the UC1 diagram, and it was too tall for one image, so I lowered its resolution.
- **Next:** In W12, take part in the cross-team review of the design and answer the findings on UC3, AD-08 and question 5.

## W12
- **What I did:**
  - Reviewed Team E's Design Specification v1.0 (chapters 1 to 4, chapter 11 deployment and chapters 21 and 22): 7 findings in `reviews/W12/review_team_E.md`, consolidated by Josué.
  - Reviewed Team B's SAD v1.0 (§1 roadmap, §2 architecture background, §3.5 deployment view and appendix A decision log): 7 findings in `reviews/W12/review_team_B.md` by the deadline of Tue 1 Dec 18:00, after Alfonso corrected the plan (we review Teams B and C, Teams E and F review us).
  - Closed Issue #67 (my review of Yasmine's UC2 and activity diagrams) after Yasmine fixed all 6 findings.
  - Checked the UC3 diagrams for review #71 comment 3 (returning one item closes the whole rental): in `detailed_design.md` §2.3 a rental has one open line per item, each line is closed alone on return, the receipt lists the serial number of every line, and `selectRentalPeriod(lineNumber, days)` is the same as in the diagram.
  - Wrote the team work log W12.
- **Hours:** 7 h
- **Problems:**
  - The plan named Teams E and F until Tue 1 Dec 12:07, so the review of Team B had to be written in a few hours before the deadline of 18:00.
  - Alfonso's groups of findings gave the answers of #70 and #71 to the owners of each document, so my part was only the UC3 check, and I had to wait for Haifa's reply before changing the text.
- **Next:** In W13, check that UC3 follows the design v1.1 (Contract 14, the SSD of UC3 and the UI classes use `selectRentalPeriod(lineNumber, days)`), and prepare the final design milestone and the final presentation.

## W13
- **What I did:**
  - Installed JDK 17 and Maven and checked that `mvn test` passes (setup guide `src/README.md`).
  - Wrote UC3 Process Rental (contracts 10 to 15) following my DSDs: the domain classes `Rental`, `RentalLineItem`, `Customer` and the value classes `LineTerms`, `RentalData`, `TaxLine` and `RentalTotals`, and `RentalHandler` with `makeNewRental`, `enterCustomerID`, `registerCustomer`, `enterRentalItem`, `selectRentalPeriod`, `endRental` and `cancelRental` (commits of Mon 7 Dec).
  - Rules in the code: rental periods of 1, 3 or 7 days (BR-15), fee = fee per day x days, due date = rental date + days, deposit not taxed (BR-10), customer with an overdue rental refused (BR-12), item hold with the store database and rent from the local copy when it is not available, default tax rate when the Tax Calculator is not available (IR-05).
  - Wrote the unit tests of every class of UC3 in `tests/java` (domain classes, Item and ProductDescription additions, and `RentalHandler` with fakes of the repositories, the store database sync, the Tax Calculator and the settings).
  - Wrote `makePayment` of `RentalHandler` with the `PaymentMethods` of UC1 (`pay`, and `giveUp` before another tender when a card got no answer): the items become Rented, the rental and its Accounting record are saved, and the receipt with the serial number of every item and the deposit apart is printed. `cancelRental` voids a card that got no answer. Added the unit tests of the cash payment, wrong amount, declined card and card without an answer.
  - Found and fixed an error of my own code: `Rental` kept its transaction ID twice, so the receipt number and the date were empty; it now sets them as `Sale` does. `CashierSession.createRental` creates the rental and adds it to the session, as `createSale`.
  - Added the small changes UC3 needs in shared classes: getters and setters of `Transaction`, constructors and `markRented()` of `Item`, constructor and `rentalData()` of `ProductDescription`.
- **Hours:** 8 h
- **Problems:**
  - `Transaction`, `Item`, `ProductDescription` and `CashierSession.createRental` are shared with other use cases and were still empty, so my changes may touch the same lines as theirs.
  - The payment was blocked until Alfonso pushed `PaymentMethods` and `canBePaid` (Tue 8 Dec, afternoon), so `makePayment` was written later than the rest of UC3.
  - A new customer of UC3 and the saved rental are not stored yet: `saveCompleted` needs the SQLite repositories.
  - `Item.markRented()` is not in the design class diagram; it has to be added to the design.
- **Next:** Check UC3 with the SQLite repositories when Borja pushes them, write the alternative flows of UC3 (extensions) and their tests, and prepare the final presentation.

## W14
- **What I did:**
  - Wrote `RentalController` with the 8 routes of UC3 (system_interfaces.md §3.4): `POST /api/rentals`, `PUT` and `POST .../customer`, `POST .../lines`, `PUT .../lines/{lineNumber}/period`, `POST .../end`, `POST .../payment` and `DELETE /api/rentals/{rentalID}`, with the answers 404 (unknown rental, customer or serial number), 409 (overdue customer, item not available, rental not ended) and 400 (other period). Added `RentalHandler.currentRental()` and one rental at a time inside an open session. Tests TC-API-20 to TC-API-24 with the real handler and SQLite.
  - Wrote the integration tests of UC3 with the real SQLite repositories (`RentalWithSqliteTest`, TC-UC3-INT-01 to TC-UC3-INT-06): what a rental saves (transaction, line, payment, customer, Accounting record, record for the store database), refused and cancelled rentals, overdue customer, store database down (local hold), Tax Calculator down (default rate and tax to correct) and the saved rental read back as an open rental.
  - Reviewed the UC3 tests as asked by Alfonso: removed 11 tests that only checked a getter or repeated another test, and the database checks of the controller test that the integration test already covers.
  - Gave every UC3 unit test its case number (TC-UC3-01 to TC-UC3-49) and wrote the test plan v0.1.5 to v0.1.8: UC3 unit, API and integration cases (section 5.5), the acceptance test cases AC-01 to AC-05 of SRS §4.1 with our test data and stubs (section 5.6) and the traceability of UC3 (section 6.6).
- **Hours:** 6 h
- **Problems:**
  - The test data had no `default_tax_rate` setting, so the default tax rate could not be read when the Tax Calculator was down; I told Borja and he added it to the test data on Sun 13 Dec (my integration test no longer adds it itself).
  - The card and check payment of a rental (FR-64, FR-65, FR-67) have no rental test case yet; they use the payment methods of UC1, which are tested there.
- **Next:** Run the acceptance test cases AC-01 to AC-05 and write their results in the test report (W15), and prepare the release and the investment pitch (W16).

## W15
- **What I did:**
  - Made the acceptance run of AC-01 to AC-05 (SRS 4.1): wrote `SaleAcceptanceTest`, which runs each case on the whole POS through the system API (routes of `SaleController`, real `SaleHandler`, SQLite with the test data, real cash and card payment methods, simulated card reader and printer, Payment Service stub behind its adapter). AC-01 card approved, AC-02 unknown item, AC-03 cash with change, AC-04 card declined, AC-05 Payment Service not available (retry approved once, or cash). All 5 cases Pass on GitHub Actions (6 tests; whole suite 597 tests, 0 failures).
  - Wrote the results of AC-01 to AC-05 in the test report (section 4.1), with the differences from the written cases (shorter timeout in AC-05, answers of the API instead of the screen).
  - Wrote the UC3 part of the test report (section 3.3): 60 cases (21 domain, 28 handler, 5 system API, 6 SQLite), all Pass; FR-30 to FR-39 covered; the card and check payment of a rental only covered through UC1 and AC-01.
  - Set AC-01 to AC-05 to Pass in the test plan v0.1.19 (section 5.6).
- **Hours:** 7 h
- **Problems:**
  - The test report structure came on Tuesday morning instead of Monday evening, so the run and the report parts were done on the last day.
  - The Payment Service stub can only decline or be late from the code, not from the screens, so AC-04 and AC-05 cannot be tried by hand in the browser; they are run by the test.
- **Next:** Release notes and investment pitch (W16), and the final presentation on Wed 30 Dec.
