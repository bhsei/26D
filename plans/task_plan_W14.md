# Team D – Task plan W14

Last update: 2026-12-10 · Owner: Alfonso (project lead)

**Goals of the week (increment 3, second week)**
1. Run NewEra POS in the browser: the routes of each controller (`ui.api`) and the screens of the prototype connected to them.
2. Finish the extensions of the use cases: the methods still marked TODO (34 at the start of the week).
3. First integration tests: handlers with the real SQLite database and the stubs.

**Rules for the code** (same as W13)
- Code follows the DCD and the DSDs; a change of the design goes to its owner (Issue or message).
- One coherent change per commit, `W14 - <summary>; <description>`, `git pull --rebase` before every push.
- Every class or route you push comes with its tests.

**Who does what**

| Who | Part |
|---|---|
| **Alfonso** | Jackson in the pom and the wiring of `PosApplication` (adapters, repositories, handlers, controllers, background jobs); `SaleController` and `RentalReturnController`; UC5 extensions 5b and 7b (`findRentalsOfCustomer`, `selectRental`, `makePayment`) |
| **Yasmine** | Card and check refunds (`CreditCardPaymentMethod.refund`, `CheckPaymentMethod.refund`), `approveCashRefund` and `checkRefundStatus` in `ReturnHandler` (contracts 9 and 30), `Refund.approve`; `ReturnController` |
| **Avni** | `RentalController`; integration tests of UC3 with SQLite; acceptance test cases of the SRS (AC-01 to AC-05) in the test plan |
| **Josué** | The 12 operations of `ManagerHandler` and the 4 left in `SessionHandler`; `SessionController` and `ManagerController` |
| **Haifa** | Review of UC5 against her DSDs; `AccountingSystemAdapter` and `CatalogSourceAdapter` with their stubs; the screens of the prototype calling the routes |
| **Borja** | The new methods of W13 in the DCD (`Sale.removeLineItem`, `Sale.line`, `ProductDescription.reduceStock`, `Item.markRented`, `RentalReturn.setRentalLine(rental, line)`, the getters used by the repositories); integration tests of the handlers with the real SQLite repositories |

**Deadlines**

| When | What | Who |
|---|---|---|
| **Sat 12 Dec, 20:00** | Jackson and the wiring of `PosApplication`: the POS starts and `/api/health` answers, the controllers have an empty `addRoutes` to fill | Alfonso |
| **Mon 14 Dec, 20:00** | Extensions and controller routes, with their tests | Owners |
| **Tue 15 Dec, 20:00** | Screens connected; integration tests; individual work logs W14 | Haifa, Borja, Avni · everyone |
| **Wed 16 Dec, 10:00** | W14 report and team work log | Alfonso |

**Next weeks (for reference)**
- W15: code complete and tested; test report in `docs/testing/`.
- W16: release notes and investment pitch in `docs/release/`.
