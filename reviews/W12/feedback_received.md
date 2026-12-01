# W12 – Review feedback received (design)

Last update: 2026-11-30 · Owner: Alfonso (project lead)

This week our design was reviewed by **Team E** (Issue #70, 13 findings) and **Team F** (Issue #71, 11 findings + a summary comment). Several findings of E and F are about the same problem, so they are grouped below and answered by the same owner. All findings are **Accepted** (as in W08: if a finding is wrong, talk to the reviewer first so that they delete it; if only part applies, it is still "Accepted" and the reply says which part we change).

**Deadlines.** Reply to each finding separately in its Issue (quote reply): **Tue 1 Dec, 10:00**. Changes applied: **Tue 1 Dec, 23:59**, one commit per file, with the Issue number. Documents at v1.1: **Wed 2 Dec, 10:00**.

**Reply format.** `Accepted.` + what changes (document, section) in one or two sentences. Short and natural, like our internal reviews.

## Findings and owners

| Group | Findings | Problem | Owner (replies) | Also changes | Proposed change |
|---|---|---|---|---|---|
| G1 | E-3, F-1 (cash part) | `refundStatus` DECLINED means "failed **or unknown**", but cash may only be paid after a confirmed failure; Contract 9 changes the Refund row, the domain model says it never changes | **Alfonso** | Yasmine (activity diagrams), Borja (§7.4), Josué (Contract 9) | Unknown stays PENDING; only a definitive failure goes to NEEDS_APPROVAL. Contract 9: a saved return only gets the CASH_PAID row of `refund_status` (as in the DSDs), the Refund row is not changed |
| G2 | E-4, F-1 (contract part), F-9 (3rd point) | `checkRefundStatus` is GET in system interfaces and POST in the DSDs, and has no contract; SSD §6.2 and contract open point 5 still say there is no operation | **Josué** | Alfonso (POST in system interfaces), Borja (SSD §6.2) | New Contract 30 `checkRefundStatus()`; POST everywhere; close open point 5 |
| G3 | E-5, F-5 | `removeItem`, `overridePrice`, `cancelSale`, reprints and the cancel operations of UC2, UC3, UC5 have no contract; the design specification says that every operation is covered | **Josué** | Borja (SSDs), Alfonso (`design_specification.md` §1) | Contracts 31 to 3x for the state-changing operations (overridePrice, removeItem, cancelSale and the other cancels); read-only operations (reprints, lists, status) listed as "no contract needed, read only" |
| G4 | E-1, F-4 | QA-16 says only one rental of an item succeeds, but offline rentals can create a conflict that is recorded and never resolved | **Borja** | Alfonso (QA-16 in drivers, `resolveRentalConflict` in system interfaces) | QA-16 holds while the store database is reachable (hold); offline it is a documented trade-off. `resolveRentalConflict` keeps the rental that has the item and closes the other with a full refund of fee and deposit |
| G5 | E-2 | A second return of the same sale at another register is an accepted risk with no compensation | **Yasmine** | Alfonso (`detailed_design.md` §7, system interfaces) | When the store database does not answer `returnedQuantities`, a return of a sale with earlier returns at other registers is refused ("try again later"), as for `SALE_NOT_AVAILABLE`; the accepted risk is removed |
| G6 | E-6 | Offline login with the local employee list has no maximum age | **Josué** | Alfonso (system interfaces, QA-07) | Maximum age in the settings (proposed 24 h); older list: offline login refused, the register shows "HR System not available" |
| G7 | E-7, E-8 | One database user with "insert only" cannot set `is_checked` / `is_resolved`; "completed rows never change" vs. deleting local rows after 90 days | **Borja** | – | Permissions table: the two manager updates as allowed updates; immutability scoped to the store database, retention only for the local copy |
| G8 | E-9 | A permanently REJECTED Accounting record blocks the queue and there is no recovery operation | **Borja** | Alfonso (manager operation in system interfaces) | Manager operation to resend a corrected record (new record with the same transaction ID, audited) |
| G9 | E-10, F-10 (QA-09, trade-offs) | QA-09 says PINs are "stored encrypted" (they are a salted hash); trade-offs mention open questions 1 and 5 | **Alfonso** | – | QA-09 → salted hash; trade-offs aligned with §5 |
| G10 | E-11, E-12, E-13, F-9 (1st and 2nd point), F-11 | UI design: SRS v1.3 as input, "new" in the prototype column, `listSessionsToReview()` without manager ID and PIN, open points still listed, navigation after the receipt | **Yasmine** | Josué (UI classes), Borja (SSD `listSessionsToReview`, `selectRentalPeriod`), Josué (Contract 14), Haifa (`ui_prototype.md` SRS version) | Inputs SRS v1.4; prototype column with the real file; manager parameters; §5.3 closed; one screen after the receipt |
| G11 | F-2 | UC5: `cancelRentalReturn` after an approved payment, or a crash before `confirmRentalReturn` | **Haifa** | Josué (Contracts 4, 28), Alfonso (system interfaces §3.5) | Cancel refused after an approved payment (`409`); the payment and the return are saved together, as in UC1 |
| G12 | F-3 | Returning one item closes the whole rental | **Haifa** | Josué (Contract 28), Borja (domain model), Avni (UC3) | The rental closes only when no open rental line items remain; `findRental` by receipt number shows the open lines to choose from |
| G13 | F-6 | Contracts 3 and 15 have no tax fallback | **Josué** | – | Default tax rate and `taxToBeCorrected` in Contracts 3 and 15, as in Contract 26 |
| G14 | F-7 | The catalog import could change the status of rented items or items under maintenance | **Borja** | Alfonso (CatalogImport in system interfaces), Josué (Contract 16) | The import never changes the status of a Rented item; an item under maintenance becomes Available only if the import marks it as repaired |
| G15 | F-8 | Item holds after a crash: where they are kept and who removes them | **Borja** | Josué (Contract 16), Alfonso (system interfaces) | Holds kept in the local database; removed at start-up; manager operation to remove an old hold |
| G16 | F-10 (other points) | Contract open points 3–7 still open; `architecture.md` §4.4 (number of registers), AD-06 "proposed for v1.3", context view says the Tax Calculator is used for returns | **Haifa** | Josué (contract open points), Yasmine (context view) | Close or update each point |

## Severity count (statistics form, our scale High / Medium / Low)

| From | High (Moderate, Major) | Medium (General) | Low (Minor) | Total |
|---|---|---|---|---|
| Team E | 4 | 6 | 3 | 13 |
| Team F | 8 | – | 3 | 11 |
