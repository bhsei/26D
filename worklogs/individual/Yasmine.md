# Individual Work Log – Yasmine Chkoundali

**Team:** D · **Project:** NewEra POS · **Role:** Requirements · UI/UX

---

## W01

- **What I did:** Researched project ideas with the team and checked whether they were feasible for the course. Helped prepare the project proposal presentation.
- **Hours:** **[3]**
- **Problems:** Choosing one idea without knowing the course requirements in detail.
- **Next:** Help set up the repository and look into what the system needs.

## W02

- **What I did:** Looked into the functionality and interfaces the POS system would need, and took part in the discussion on how to divide the tasks.
- **Hours:** **[3]**
- **Problems:** It was not clear what content had to be uploaded each week.
- **Next:** Follow the course topics to decide which documents to produce.

## W03

- **What I did:** Nothing. This was a holiday week with no class.
- **Problems:** None.
- **Next:** Resume work after the holiday.

## W04

- **What I did:** Took part in the team discussion after the teacher's remark about the GitHub update, and in the explanation letter to the teacher.
- **Hours:** **[<1]**
- **Problems:** We had misread the presentation schedule and assumed no progress was expected in a week without new content.
- **Next:** Prepare the first progress presentation and choose a process model.

## W05

- **What I did:** Worked on my catch-up tasks: added the project proposal PDF to the repository (`docs/release/project_proposal.pdf`), wrote the project overview page (`docs/project_overview.md`) and wrote this work log.
- **Hours:** **[4]**
- **Problems:** Finding which slides were the official project proposal among the team files.
- **Next:** In W06, write the stakeholders document and the elicitation plan, and review the requirements conventions.

## W06

- **What I did:** Wrote the stakeholders and users document : stakeholder list with their interests and a cashier persona. Wrote the elicitation plan : techniques with their rationale and 14 interview questions for a cashier and a store manager. Reviewed Josué's requirements conventions and traceability template and left my comments in a GitHub Issue.
- **Hours:** **[6]**
- **Problems:** Choosing realistic details for the persona and the questions without having observed a real shop till yet.
- **Next:** In W07, write the fully dressed use case UC2 Handle Returns and help prepare the first complete SRS draft.

## W07

- **What I did:** Fixed the review findings on my two W06 documents (stakeholders v0.2 and elicitation plan v0.3, reviews #20 and #21) and answered each comment. Filled in my row of the README team table (#15). Wrote UC2 Handle Returns fully dressed in the SRS (§3.2.2) with FR-20 to FR-29, the user interfaces section (§3.1.1, one subsection per prototype screen) and the usability requirements (§3.3, NFR-13 to NFR-18). Checked the screen descriptions against the prototype.
- **Hours:** **[6]**
- **Problems:** The SRS sections were late because I started after the deadline. Some rules for returns are still open (refund period, return without receipt, card refund when the card is not present), so I listed them as open issues. The prototype does not show everything the SRS requires yet (PIN check, quantity already returned, finding a rental by receipt number).
- **Next:** Fix the findings of the SRS v0.9 review in my sections before SRS v1.0, and help with the design work in W08.

## W08

- **What I did:** Reviewed Team F's SRS v0.3 (ch. 1–2, §3.1 and ch. 4) and wrote 8 findings (Y1–Y8) for the consolidated review. Answered my 6 findings from Teams B and C (B-D06, B-D13, B-D21 in #50, and #28, #37, #48). Changed UC2 and FR-22 to FR-27 in the SRS (manager approval for cash refunds, refund status check, condition of returned items and stock, refund of the tax charged in the sale) and the usability section. Updated the elicitation plan to v0.4 (Q-06 scale, new questions for NFR-06 and NFR-13, observation checklist).
- **Hours:** **[10]**
- **Problems:** A merge conflict in the review file and a broken FR table in SRS.md, both caused by editing the same files as other teammates; I fixed them by redoing the edits from the latest version. Some answers depend on decisions that are still open (days before a check can be refunded in cash, what to do with items that are not resellable).
- **Next:** Check my sections in SRS v1.1, and take the next tasks of the W09 plan.

## W09

- **What I did:** Drew the context view (§4.1) and two sequence diagrams of the interaction view (§4.3) of the architecture: UC1 paid by credit card through the layers, and the Payment Service not answering, with a retry that reuses the same transaction ID (IR-02). Reviewed the system interfaces (v0.2) and posted 8 findings in a GitHub Issue (#55). Answered the two findings of review #56 about my views: I added the void when the cashier gives up the card payment (AD-07, IR-15) and the store database server in the context view (DC-09).
- **Hours:** **[9]**
- **Problems:** I started the views late, so Alfonso could review them only on the same day. The first version of my second diagram missed the void when the cashier gives up the card payment, and Alfonso found it in review #56.
- **Next:** W10: write the screens and navigation of the UI design (`ui_design.md`) and review Alfonso's storage interfaces.

## W10

- **What I did:** Wrote the user interface design (`ui_design.md`, v0.2): the screens of the cashier and of the store manager with their system operations (§1), the navigation diagram of UC1 to UC5 with 17 error and fallback messages (§2), and 12 UI rules taken from the usability requirements NFR-05, NFR-06 and NFR-13 to NFR-18 (§3). Reviewed Alfonso's system interfaces (v0.4, §3.6 to §3.9 and the storage interfaces of §4.3) and posted 10 findings in a GitHub Issue (#60). Answered the 6 findings of Borja's review of my UI design (#57): I accepted all of them, split the screen M-03 into three screens (M-03, M-05, M-06), added the missing menu entries, and corrected the rows of S-01, S-06 and D-01.
- **Hours:** **[5]**
- **Problems:**The documents changed while I worked: Alfonso's system interfaces v0.4 and Avni's change of S-05 came on Monday, so some rows of my screen table were out of date and I had to correct them after Borja's review. I also wrote the screen list from the interface table without checking the menu entries, so S-03 and the manager screens had no way to be opened; I found this only in the review.
- **Next:** W11: check that Josué's class diagram and Alfonso's screen table follow my changes, and take my tasks from the W11 plan.

## W11

- **What I did:** Drew the design sequence diagrams of UC2 Handle Returns (makeNewReturn and findSale, enterReturnItem, confirmReturn, approveCashRefund, checkRefundStatus) and four activity diagrams (card refund, pending refund, accounting sender, store database sync), and added them to the detailed design (§2.2 and §4). Finished the UI design as v1.0 (`ui_design.md`): pending refund mode of S-07 and S-09, S-05 with the tenders and the cancel, reprint of the last receipt from the menu, all open points closed, and the navigation diagram updated; then corrected the S-06 and M-05 rows after review. Reviewed Avni's UC3 design sequence diagrams and SRS Q5 and posted 7 findings in a GitHub Issue. Fixed the findings of the reviews on my UC2 diagrams: Alfonso's (`ManagerApproval.check`, a return that is already saved is not saved twice), Avni's #67 (6 findings: first `refund_status` row inside `saveCompleted`, quantity already returned from the store database, POST for `checkRefundStatus`, cash refund through `PaymentMethod.refund`, store data update in the store sync, traceability) and Borja's (`refund` with the employee ID and `ConfirmResult`).
- **Hours:** **[10]**
- **Problems:** In `approveCashRefund` I saved a return twice when a pending card refund had failed (duplicate transaction and Accounting record); Alfonso found it by checking the data model, and I fixed it. Reviews and answers depended on files that changed meanwhile (system interfaces, design class diagram), so I had to pull and check again before each commit, and one fix of #67 changed an earlier request, so I told the other team members which of their documents must follow.
- **Next:** W12: prepare the cross-team design review of the other team's documents, answer the findings on my design documents, and fix them before the next version.

## W12

- **What I did:** Reviewed the design documents of two other teams: Team F (7 findings, Y1 to Y7) and Team C (SAD v1.3, sections 1, 2, 3.1 and 3.2; 6 findings, Y1 to Y6). Read the reviews #70 (Team E) and #71 (Team F) of our design and fixed my part: the return of a sale is refused when the store database does not answer (`findSale`, detailed design §7), only a confirmed DECLINED sends a refund to NEEDS_APPROVAL while PROCESSING or no answer stays PENDING (`confirmReturn`, `checkRefundStatus` and the two refund activity diagrams), and the context view says that a return does not use the Tax Calculator. Updated the UI design to v1.1 (SRS v1.4 as input, real prototype file of each screen, `listSessionsToReview(managerID, pin)`, one screen after the receipt, open points closed). Answered my findings in the Issues #70 and #71 (Findings 2, 11, 12, 13 and Comments 9 and 11).
- **Hours:** **[7]**
- **Problems:** I first reviewed Teams E and F, but the plan says Teams B and C; Alfonso corrected this on 1 December and I did the Team C review again (the Team F review stays as extra feedback). My Team C review conflicted with Haifa's, and one commit of `architecture.md` conflicted because Haifa had already fixed the same line, so I redid the push from the latest version. The reviews arrived on Monday and the deadline for the fixes was Tuesday evening, so most of the work was done in two days.
- **Next:** W13: check that my UC2 documents and the state names (NEEDS_APPROVAL) are the same in the design class diagram, system interfaces and detailed design §2.2, and take my tasks from the W13 plan.

## W13

- **What I did:** Wrote the code of UC2 Handle Returns for the main success scenario with a cash sale, with 50 unit tests: `ReturnLineItem`, `Return` (sale, lines, quantity left to return, refund total, completion, restock of the resellable items, tax from the sale, Accounting record, receipt lines), `ReturnHandler` (`makeNewReturn`, `findSale`, `enterReturnItem`, `removeReturnItem`, `confirmReturn`, `cancelReturn`), `Refund`, `RefundOutcome`, `CashPaymentMethod.refund`, and the result classes `QuantitiesResult`, `SaleView`, `ReturnLineResult`, `TransactionResult` and `ConfirmResult`. I also added `Sale.isWithinRefundPeriod` (30 days, BR-07) and `CashierSession.createReturn`, which were empty methods of UC2 in files of Alfonso and Josué, and told them. Wrote the test plan v0.1 with Josué and the 39 unit cases and the traceability of UC2 (v0.1.3). Corrected the note of the `approveCashRefund` DSD after Alfonso's remark (the approval is a new `CASH_PAID` row of `refund_status`; the `Refund` row does not change, Contract 9) and re-rendered the image.
- **Hours:** **[6]**
- **Problems:** The test plan was one day late (due on Sunday, pushed on Monday). Maven was not installed on my computer, so I installed it before the first test. `Sale` and `SaleLineItem` were still empty on Monday and Tuesday morning, so I could only write the classes that did not depend on them first; Alfonso pushed UC1 on Tuesday afternoon and I wrote `findSale`, `enterReturnItem` and `confirmReturn` on his code. The card refund, `checkRefundStatus` and the approval of a cash refund (Contracts 8 for cards, 9 and 30) are not written, so the main scenario is finished only for sales paid in cash.
- **Next:** W14: the card refund and the cases 9b of UC2 (declined gives `NEEDS_APPROVAL`, no answer or `PROCESSING` stays `PENDING`), `checkRefundStatus` (Contract 30), `approveCashRefund` (Contract 9), the cases TC-UC2-40 to TC-UC2-46 of the test plan, and the receipt number of the original sale on the return receipt (FR-29) with Alfonso.

## W14

- **What I did:** Finished the code of UC2 Handle Returns for increment 3 with 25 new unit and API tests. `ReturnHandler.approveCashRefund` (Contract 9: a store manager approves the cash refund before the save or after it, with the drawer, the stock, the receipt and a new `CASH_PAID` row with the manager and the reason) and `checkRefundStatus` (Contract 30: a pending card refund becomes `CARD_REFUNDED`, `NEEDS_APPROVAL` or stays `PENDING`), following what Alfonso did for UC5. `CheckPaymentMethod.refund` (a check is refunded in cash only with a store manager) and `CreditCardPaymentMethod.refund` (the Payment Service gets the transaction ID and the payment reference, never the card number; no answer gives one status check with the same ID). `ReturnController` with one route for each operation of the handler, and `GET …/refund` for S-07 and S-09 (pending refund mode, §3.8) for UC2 and UC5. Updated the test plan to v0.1.12: TC-UC2-40 to TC-UC2-50 and TC-UC2-52, TC-API-30 to TC-API-32, and the traceability of UC2.
- **Hours:** **[6]**
- **Problems:** `PaymentMethod.refund` had no transaction ID, but the Payment Service needs it for a retry and for the status check (IR-02), and the payment reference of the sale alone is the same for two returns of one sale. I asked Alfonso, who agreed (same as finding 5 of #75), and I changed the signature in one patch: the interface, the three payment methods, the three calls of `RentalReturnHandler`, the tests and the design documents. The routes `GET …/refund` were in the screen description (§3.8) but not in the operation table, so S-07 and S-09 could not have worked in pending refund mode; Alfonso confirmed them and added the `refund-status` call. One patch did not apply because Josué and I had both raised the version of the test plan on the same day, so I redid the plan part from the latest version.
- **Next:** W15: write the acceptance case TC-UC2-51 (a return paid in cash and a return paid by card, through the API with the simulators), show the receipt number of the original sale on the return receipt (FR-29) with Alfonso, try S-07 in the browser with the demo data and fix what does not work, and take my part of the test report.

## W15

- **What I did:** Wrote the acceptance case TC-UC2-51 (`ReturnAcceptanceTest`): a tent is sold with the routes of `SaleController` and returned with the routes of `ReturnController`, once paid in cash (`CASH_PAID`) and once by card (`CARD_REFUNDED`, the Payment Service stub approves the refund of the return), with the real payment methods, the card reader, the printer and the stub; the refund is the total of the sale. Added FR-29: the receipt of a return shows the receipt number of the original sale (`Receipt.originalReceiptNumber`, filled by `Return` and read from the local database for a reprint; TC-UC2-53 and the domain class diagram with its image), in one commit for each file. Updated the test plan to v0.1.14 and v0.1.15 (TC-UC2-51 and TC-UC2-53 Pass, traceability of FR-26 and FR-29). Tried S-07 in the browser with the demo data: the hint "No open cashier session" was shown for every 409 answer, so I fixed `app.js` (it is now shown only when there is no open session; defect D-5, Issue #77). Wrote my part of the test report: the results of UC2 (section 3.2, 56 cases, all Pass), TC-UC2-51 and the browser test of S-07 (section 4.2), the defect D-5 (section 6) and the limit of the demo (section 7). Took the acceptance and inspection cases TC-UC4-100 to TC-UC4-109 (section 4.3): I ran TC-UC4-100, 101, 107 and 109 on the demo through the API (107 Pass; the three others Partly, because I did not use the screens and the offline paths cannot be run), Haifa ran TC-UC4-106 with PostgreSQL (Pass), and TC-UC4-102, 103, 104, 105 and 108 are Not run, with the automated tests that cover them. I also found that the API reads a bare JSON number as euros (`{"amount": 10000}` is 10000.00) while the test plan of UC4 says cents; I asked Alfonso and Josué what to correct.
- **Hours:** **[7]**
- **Problems:** The PostgreSQL store database is not installed on my computer, and without it the POS refuses every return (review #70 E-2: the quantities already returned at other registers cannot be checked), so I could not try S-07 with a sale myself; Haifa tried it for me with a temporary PostgreSQL (cash and card return, FR-29 on both receipts: it works), and also ran TC-UC4-106. The cases of UC4 that need a stub with no answer or a delay cannot be run by hand, because the stubs can be set only in test code. Two patches did not apply because someone had raised the version of a document on the same day (Josué took 0.1.13 of the test plan, Borja took 0.3 of the test report), so I redid them from the latest version.
- **Next:** W16: fix the defects found in the acceptance run, and take my part of the release notes and of the investment pitch (`docs/release/`) for the final pitch on 30 December.

## W16

- **What I did:** Made the demo video of a sale and a return (`docs/release/demo_sale_return.mp4`, 2 min 8 s, with captions and a computer-generated English voice-over): log in, a sale of three products with a wrong code, the payment in cash with the change, the receipt, and the return of one item with its refund. It was recorded on the real screens with the demo data and a PostgreSQL store database, with a script that clicks and types as the cashier. Made six screenshots for the slides (S-02, S-04, S-05, S-06 for the sale and for the return, S-07) in `assets/`. Wrote what the cashier can do in UC1 and UC2 in the release notes (sections 2.1 and 2.2).
- **Hours:** **[7]**
- **Problems:** A return needs the store database, so the video could not be made with the local database only.
- **Next:** The course ends with the pitch on Wednesday 30 December.
