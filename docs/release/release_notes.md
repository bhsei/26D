# Release Notes – NewEra POS 1.0

Team D · Software Engineering · BUAA · Release (W16)

| Version | Date | Author | Changes |
|---|---|---|---|
| 0.1 | 2026-12-24 | Alfonso | Structure, owners of each section, summary (§1), what is in the release (§2), run with the demo data (§3.1) and versions of the documents (§6) |
| 0.2 | 2026-12-27 | Yasmine | What the cashier can do in UC1 (§2.1) and UC2 (§2.2), link to the demo video |
| 0.3 | 2026-12-27 | Haifa | What the cashier and the store manager can do in UC4 (§2.4), link to the demo video of the store manager |
| 0.4 | 2026-12-28 | Avni | What the cashier can do in UC3 (§2.3) |
| 0.5 | 2026-12-28 | Alfonso | Versions of the test plan and of the investment pitch (§6) |
| 0.6 | 2026-12-28 | Borja | Known limitation: stored payment data is not encrypted yet (§5, NFR-20); versions of the data model and of the test report (§6) |

These notes describe the first release of NewEra POS: what it does, how to install and run it, how it was tested and what it does not do yet. The details are in the documents of section 6.

## 1. Summary

Owner: Alfonso.

NewEra POS is the point of sale of a store that sells and also rents equipment, such as kayaks and bikes. On one register the cashier sells, takes returns, rents equipment and takes it back, and pays in cash, by card or by check. The register keeps working when the network or an external system is down: it saves everything in its own database and sends it later.

| | |
|---|---|
| **Release** | NewEra POS 1.0, Wed 30 Dec 2026 |
| **Use cases** | UC1 Process Sale, UC2 Handle Returns, UC3 Process Rental, UC4 Start Up and cashier session, UC5 Return Rental |
| **Users** | Cashier; store manager (exceptions, close of session, reorder list) |
| **External systems** | Payment Service, Tax Calculator, Accounting System, HR System (stubs in this release, behind adapters) |
| **Technology** | Java 17, Javalin, Maven; SQLite on each register, PostgreSQL for the store database; the screens are web pages served by the register |
| **Size** | 177 classes, about 12,200 lines of code and 12,700 lines of tests |
| **Tests** | 599 automated tests on every push (GitHub Actions, with PostgreSQL); test report: 379 test cases, 0 failing |

## 2. What is in the release

Owner of each use case: its section. One short line per thing the user can do, in the words of the user, and the screen where it is done.

### 2.1 UC1 Process Sale (Yasmine)

| What the cashier can do | Screen |
|---|---|
| Scan or type each item, with its quantity: the name and the price come from the catalog, and an unknown code is refused with a clear message | S-04 Sale |
| Remove a line, or cancel the whole sale before the payment: nothing changes in the stock | S-04 Sale |
| Change the price of an item with the approval of a store manager | S-04, with D-01 Manager approval |
| See the subtotal, the tax and the total before the customer pays | S-05 Payment |
| Take the payment in cash: the POS calculates the change and opens the drawer | S-05 Payment |
| Take the payment by card or by check. When it is declined, or when the Payment Service does not answer, try again or choose another way to pay: nothing is saved until a payment is accepted | S-05 Payment |
| Print the receipt, and print it again | S-06 Receipt |

After the last item a sale needs three clicks when the customer pays the exact amount in cash. When the stock of a product is too low, the POS warns the cashier but does not block the sale. When the Tax Calculator does not answer, the POS uses the default tax rate and marks the sale to be corrected later. When the store database is not reachable the register keeps selling and sends the sales later.

The video [demo_sale_return.mp4](demo_sale_return.mp4) (2 min 8 s, with the demo data and an English voice-over) shows a sale paid in cash and then the return of one of its items.

### 2.2 UC2 Handle Returns (Yasmine)

| What the cashier can do | Screen |
|---|---|
| Find the sale by the number of its receipt, up to 30 days after the sale | S-07 Return |
| See what the customer bought and what was already returned, also at another register of the store | S-07 Return |
| Take back one item, some of them or all, and say if each one can be sold again: only those go back to the stock | S-07 Return |
| See the refund before confirming it: the price paid plus its tax | S-07 Return |
| Refund the same way the customer paid: in cash or on the card. A check, or a card that refuses the refund, is refunded in cash with the approval of a store manager | S-07, with D-01 Manager approval |
| Find a card refund that is not confirmed yet, and ask the Payment Service again | S-02 Menu, then S-07 |
| Cancel before confirming: nothing changes | S-07 Return |
| Print the receipt of the return, which shows the number of the original sale, and print it again | S-06 Receipt |

A return needs the number of the receipt and the connection to the store database (section 5): without it the POS cannot check what was already returned at the other registers.

### 2.3 UC3 Process Rental (Avni)

| What the cashier can do | Screen |
|---|---|
| Start a rental and enter the customer ID: the POS finds the customer, also one registered at another register of the store | S-08 Rental |
| Register a new customer with one click: the POS gives the new customer ID and keeps no other personal data | S-08 Rental |
| See at once when a customer has an overdue rental: that customer cannot rent until the item is returned | S-08 Rental |
| Scan or type the serial number of each item: the POS shows its name, the rental fee per day and the deposit, and refuses an item that is rented, under maintenance, already in this rental or held at another register | S-08 Rental |
| Choose the rental period of each item, 1, 3 or 7 days, and change it before the end: the POS shows the rental fee and the due date | S-08 Rental |
| End the rental and see the rental fee, the tax, the deposit and the total before the customer pays | S-08 Rental |
| Take the payment in cash, by card or by check, as for a sale: after the payment each item is rented | S-05 Payment |
| Cancel before the payment: the items stay available and nothing is saved | S-08 Rental |
| Print the receipt, with the customer and the due date | S-06 Receipt |

The tax is only on the rental fee: the deposit is not taxed, and the customer gets it back when the item is returned in good condition (UC5). Each item is held for the rental while the cashier works, so two registers cannot rent the same item at the same time. When the store database is not reachable, the register rents from its own copy, keeps the hold on the register and sends the rental later; it then checks only the overdue rentals that it made itself. When the Tax Calculator does not answer, the POS uses the default tax rate and marks the rental to be corrected later. A rental that is left unfinished is cancelled when the next one starts, so the register is never blocked.

### 2.4 UC4 Start Up and cashier session, store manager (Haifa)

**Cashier**

| What the cashier can do | Screen |
|---|---|
| Log in with the employee ID and the PIN, and count the opening cash in the drawer to start the session | S-01 Login |
| Log in when the HR System is down: the POS uses the employee list it saved last and says from when it is | S-01 Login |
| See who is logged in, the register and whether the external systems are up | S-02 Menu |
| Start a sale, a return, a rental or a rental return | S-02 Menu |
| Finish a card refund that was still pending: ask the Payment Service again, or pay it in cash with the approval of the store manager when it was refused | S-02 Menu, then S-07 or S-09 |
| Print the last receipt again | S-02 Menu |
| Count the closing cash and close the session; if the difference is larger than 5,00 €, the store manager reviews the session later | S-03 Close session |

A session cannot be closed while a sale, return, rental or rental return is still open. When the store database is not reachable the register keeps working and sends the session and the sales later.

**Store manager**

The store manager opens _Manager functions_ on the menu and enters the employee ID and the PIN for every action; there is no separate manager login.

| What the store manager can do | Screen |
|---|---|
| See the products below the reorder threshold and the products whose stock must be checked | M-01 Reorder and stock check |
| See the items rented twice by two registers and decide which rental stays, with a reason | M-01 Reorder and stock check |
| Review the sessions with a cash difference larger than 5,00 €, or interrupted before the cash was counted, and confirm the review with a reason | M-02 Sessions to review |
| Change the default tax rate | M-03 Default tax rate |
| Import the product catalog from the file of the back-office system | M-04 Catalog import |
| Disable or enable an employee in the local list of the register | M-05 Local employees |
| See the queue of records for the Accounting System and send a rejected record again, with a reason | M-06 Accounting queue |
| Approve a price change, a cash refund or a damage on a rental return | D-01 Manager approval, over S-04, S-07 and S-09 |

The video [demo_session_manager.mp4](demo_session_manager.mp4) (1 min 39 s, with the demo data, the PostgreSQL store database and an English voice-over) shows a cashier session closed with 10,00 € missing and then the store manager screens, the review of that session included.

### 2.5 UC5 Return Rental (Borja)

| What the cashier can do | Screen |
|---|---|
| Find the rental by the serial number of the item or by the number of the rental receipt | S-09 Return rental |
| Find it with the customer ID when the customer has no receipt: the POS lists the open rentals of the customer | S-09 Return rental |
| Take back an item that was rented at another register of the store | S-09 Return rental |
| See at once whether the item is late, the late fee with its tax, and what the customer gets back from the deposit | S-09 Return rental |
| Record a damage with a description: a store manager confirms it, the store keeps the whole deposit and the item goes to maintenance | S-09, with D-01 Manager approval |
| Refund the deposit the same way the customer paid: in cash or on the card. A check, or a card that refuses the refund, is refunded in cash with the approval of a store manager | S-09, with D-01 Manager approval |
| Charge the rest when the late fee is larger than the deposit | S-09, then S-05 Payment |
| Cancel before confirming: the rental stays open and nothing changes | S-09 Return rental |
| Print the receipt, and print it again | S-06 Receipt |

The late fee is one day of rental for each whole day late. After the return the item can be rented again at every register of the store. When the store database is not reachable, the register finds only the rentals that it made itself.

## 3. Install and run

### 3.1 Run with the demo data (Alfonso)

Java 17 and Maven are needed.

| What | Command |
|---|---|
| Run the tests | `mvn test` |
| Start the POS with the demo data | `mvn compile exec:java -Dpos.demo=true`, then open http://localhost:7070 |
| Log in | Cashier `E-100`, PIN `1234`; store manager `E-200`, PIN `9999` (HR System stub) |

The demo data has 6 products to sell, 2 kayaks and 2 bikes to rent, and a rental of the kayak `KY-0001` by the customer `R01-C000001`, 2 days late, to show UC5. The local database is the file `newera-pos-R01.db`; delete it to start again. Without the store database the register works offline: a return (S-07) is refused, because it needs the store database (section 5).

### 3.2 Install with the PostgreSQL store database (Josué)

The store database is shared by all the registers of a store. Without it the register works offline with its local copy, but a return (S-07) is refused (section 5). PostgreSQL 16 is needed (the tests of GitHub Actions use the same version).

**1. Create the store database and load the scripts** (as the owner of the database, for example `postgres`; the scripts are in `src/main/resources/db/`):

| Step | Command |
|---|---|
| Create the database | `createdb newera` |
| Tables | `psql -d newera -f src/main/resources/db/store_schema.sql` |
| Rights of the register | `psql -d newera -f src/main/resources/db/store_permissions.sql` |
| Password of the register user | `psql -d newera -c "ALTER ROLE pos_register PASSWORD 'choose-a-password'"` |
| Demo data (only for the demo) | `psql -d newera -f src/main/resources/db/demo_data_store.sql` |

`store_permissions.sql` creates the user `pos_register` without a password (the password is not in the repository, so set your own). This user can only insert completed transactions, make the few updates the register needs and delete nothing, so a register cannot rewrite the history of the store. Run `demo_data_store.sql` once, after the two scripts above and on the day of the demo: it loads the register `R01`, the 6 products, the 2 kayaks and 2 bikes, the customers and the rental `R01-000001`.

**2. Start the register with the store database:**

| What | Value |
|---|---|
| Password of the store user | environment variable `NEWERA_STORE_PASSWORD` (never in a file or on the command line) |
| User | `-Dpos.storeDatabase.user=pos_register` (the default `newera_pos` does not exist: `store_permissions.sql` creates `pos_register`) |
| Address | `-Dpos.storeDatabase.url=jdbc:postgresql://localhost:5432/newera` (this is the default) |
| Demo data of the register | `-Dpos.demo=true` |

```bash
set NEWERA_STORE_PASSWORD=choose-a-password
mvn compile exec:java -Dpos.demo=true -Dpos.storeDatabase.user=pos_register
```

On Linux or macOS use `export NEWERA_STORE_PASSWORD=...`. In PowerShell write `$env:NEWERA_STORE_PASSWORD="..."` and put the options in quotes: `"-Dpos.demo=true" "-Dpos.storeDatabase.user=pos_register"`. Then open http://localhost:7070. The menu shows the store database as online. If the store database has no register and no catalog, nothing is sent up: the POS keeps everything in its queue until they are there.

Other options of the register: `-Dpos.registerID` (default `R01`), `-Dpos.store` (default `NewEra`), `-Dpos.port` (default `7070`) and `-Dpos.localDatabase` (the SQLite file, default `newera-pos-<registerID>.db`).

**3. Run the tests of the store database.** Without a server they are skipped, so `mvn test` works anyway. To run them, make an empty database whose name has "test" in it and set the owner:

```bash
createdb pos_test
set POS_TEST_PG_URL=jdbc:postgresql://localhost:5432/pos_test
set POS_TEST_PG_USER=postgres
set POS_TEST_PG_PASSWORD=your-password
mvn test
```

The tests load the scripts and connect as `pos_register` (password in `POS_TEST_PG_REGISTER_PASSWORD`, none by default), so they also check that its rights are enough. GitHub Actions runs them on every push with a PostgreSQL 16 service.

## 4. How it was tested (Borja)

| Level | What is tested | Cases | Pass |
|---|---|---|---|
| Unit | The rules of the store: prices, tax, deposits, late fees, refunds, approvals | 307 | 307 |
| Integration | The use cases with the real database of the register, the system API and the store database (PostgreSQL) | 55 | 55 |
| Acceptance | Whole scenarios, as the cashier does them | 17 | 9 |
| **Total** | | **379** | **371** |

- **No case fails.** The 8 acceptance cases that are not a full Pass belong to the start-up and the cashier session: 3 were run in part and 5 were not run by hand, because the simulated external systems can be set to "no answer" only by test code. Automated tests cover that behaviour, except the time that the login takes while the background jobs run.
- **Acceptance run:** five sales (AC-01 to AC-05), returns paid in cash and by card, and the rental return on the screens, with and without the store database.
- **Every change is tested:** GitHub Actions builds the POS on a clean machine and runs the 599 automated tests, with a PostgreSQL store database, on every push.
- **Defects:** the tests found 9 defects, and all of them are fixed.

The details, case by case, are in the [test report](../testing/test_report.md).

## 5. Known limitations (Borja)

| What to know | What to do today | Next release |
|---|---|---|
| **The external systems are simulated.** Payment Service, Tax Calculator, Accounting System and HR System are stubs, and so are the card reader, the printer and the cash drawer: this release does not charge real cards | Use it for demonstrations and trials | Connect the systems and devices of the store: each one has its own adapter, so the rest of the POS does not change |
| **A return of a sale needs the store database.** Without it the POS refuses the return, because the same item could have been returned at another register | Sales and rentals go on; make the return when the connection is back | – (this protects the store) |
| **A card refund can stay pending** when the request never reached the Payment Service: asking again does not finish it, and the POS does not pay cash while the result is unknown | Check the refund with the payment provider | Send the same refund again; the Payment Service never refunds the same one twice |
| **Some cash refunds are not in the expected cash:** a refund that a store manager approves in cash after the return was saved, and the one of an item that two registers rented at the same time. The close of the session then shows a difference | The store manager gives the reason when reviewing the session | Count these refunds in the expected cash |
| **Stored payment data is not encrypted yet** (NFR-20). The POS never stores a card number, a security code or a card PIN: of a card payment it keeps only the last 4 digits, the authorization code and the payment reference, and of a check only the authorization code. These are plain text in the database of the register and of the store | Encrypt the disk of each register and of the store server, and add `?sslmode=require` to the address of the store database (§3.2) when its server uses TLS | Encrypt these fields before they are saved |
| **The printed receipt of a rental return is short:** it has no dates, condition or amount kept. The screen shows them | Show the customer the screen S-06 | Print every field |

## 6. Documents of the release (Alfonso)

| Document | Version |
|---|---|
| [SRS](../requirements/SRS.md) | 1.4 |
| [Design Specification](../design/design_specification.md) (entry document of the design) | 1.1 |
| [Architecture description](../design/architecture.md) | 1.2 |
| [Detailed design](../design/detailed_design.md) | 1.1 |
| [Domain model](../design/domain_model.md), [SSDs](../design/system_sequence_diagrams.md) | 1.1 |
| [Operation contracts](../design/operation_contracts.md) | 1.2 |
| [System interfaces](../design/system_interfaces.md) | 1.5 |
| [Data model](../design/data_model.md) | 1.3 |
| [UI design](../design/ui_design.md) | 1.1 |
| [Test plan](../testing/test_plan.md) | 0.1.20 |
| [Test report](../testing/test_report.md) | 1.1 |
| [Investment pitch](investment_pitch.md) and its [slides](investment_pitch.pptx) | 0.2 |

## 7. Team

Alfonso Pinto (project lead), Haifa Chkoundali, Borja Nicolás, Yasmine Chkoundali, Josué Rodríguez, Avni Oflaz.
