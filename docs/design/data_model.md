# Data Model – NewEra POS

| | |
| --- | --- |
| **Maintainer** | Borja Nicolás |
| **Version** | 1.3 (W16: the encryption of the card fields, NFR-20, is not in release 1.0); 1.2 (W15: Accounting record and card refund of a closed rental conflict; rental returns of other registers copied down); 1.1 (reviews #70 and #71: allowed updates of the store database user, scope of "completed rows never change", resend of a rejected Accounting record, holds of the register, resolution of a rental conflict, catalog import and item status, maximum age of the local employee list) |
| **Last updated** | W16 |
| **Part of** | Increment 2 (Design): data view ([architecture.md](architecture.md) §4.5), decision records AD-05 and AD-06 |

## 1. Purpose

This document gives the **tables of the store database and of the local database of each register**. It turns the logical database requirements of the SRS (§3.5, DR-01 to DR-20) and the [domain model](domain_model.md) into tables, columns, keys and relations. The [data view](architecture.md) says _where_ each kind of data is stored, AD-05 and AD-06 say _how_ the two databases are kept in step; this document says _what the tables are_. The names of the tables come from the names of the domain model (`ProductDescription` is the table `product`, `CashierSession` is `cashier_session`, and so on); a column has the name of the attribute, written with underscores.

## 2. Diagram

![NewEra POS data model](../../assets/data_model.png)

_24 of 24 tables shown. Editable source: [`assets/data_model.puml`](../../assets/data_model.puml) (PlantUML). Blue: table in the store database and in the local database. Green: store database only. Orange: local database only. `<<PK>>` primary key, `<<FK>>` foreign key; a column with a bullet is mandatory._

## 3. Rules for all tables

| Rule | What it means | Source |
| --- | --- | --- |
| Money in whole cents | Every amount is an integer number of cents (`price_cents`, `total_cents`…), so there are no rounding errors of floating-point numbers. The currency is one for the whole store (see §6). | DR-17 |
| Completed rows never change | A completed transaction, its lines, payments and refunds are inserted once and never updated or deleted. This rule is for the store database; the register deletes its own copy after 90 days (§6). A correction (for example, the tax of a transaction marked `tax_to_correct`) is a new `pos_transaction` row whose `corrects_transaction_id` is the original. A card refund that is still pending changes its state by a **new row** of `refund_status`, so the `refund` row itself never changes. Two kinds of rows are updated on purpose, and are not transactions: the `cashier_session` (closed, then reviewed) and, in the store database, `item.status`, `product.stock_level` and `settings`. The rule is kept by the database user of the **store database**, see §4.6. | DR-04 |
| No deletion of used rows | A product, item or customer that a transaction refers to is never deleted; a product or an item that is no longer used gets `is_active = false`. | DR-16 |
| Unique IDs without a central counter | `transaction_id` is the receipt number: register ID, a dash and the counter of the register (for example `R02-000153`). `customer_id` is built in the same way, with the letter `C` before the counter (for example `R02-C000017`). The counters are in `register_state`. | DC-09, AD-05 |
| Employees are not a table of the store | The HR System is the master of the employees. `employee_id` columns (`cashier_session.employee_id`, `reviewed_by`, `approved_by`, `confirmed_by`, `price_overridden_by`) have no foreign key. | DR-11, IR-08 |
| The original of a return is not always in the local database | A return or a rental return can refer to a sale or a rental of another register (UC2, UC5). That original is only in the store database, so the relations `pos_transaction.original_transaction_id`, `return_line` to `sale_line` and `rental_return_line` to `rental_line` are enforced by the store database only; the local database keeps the IDs without a foreign key (W13). | FR-21, AD-05 |
| One table for all four kinds of transaction | `pos_transaction.type` is `SALE`, `RETURN`, `RENTAL` or `RENTAL_RETURN`. The lines of each kind are in their own table. The amounts are always positive; the type gives the direction. | DR-03, DR-06 to DR-08 |
| Not stored at all | Full card number, security code, card PIN, PIN of an employee in plain text, any personal data of a customer other than the ID. | DR-05, DR-11, DR-18, DC-06 |

## 4. Tables

### 4.1 Catalog and stock

| Table | Meaning (domain model) | Main columns | Where | Requirements |
| --- | --- | --- | --- | --- |
| `product` | `ProductDescription` | `item_id` (PK), `name`, `price_cents`, `stock_level`, `reorder_threshold`, `is_rentable`, `rental_fee_per_day_cents`, `deposit_cents`, `is_active` | Both. Master: store database | DR-01, DR-20, DR-16 |
| `item` | `Item`: one rentable unit | `serial_number` (PK), `item_id` (FK), `status` (`AVAILABLE`, `RENTED`, `UNDER_MAINTENANCE`), `is_active` | Both. Master: store database | DR-02 |
| `item_hold` | A rental that is open at a register has a hold on the item (AD-05). `serial_number` is the primary key, so only one register can hold an item. The hold is removed in the store database transaction that stores the completed rental. A store manager can remove an old hold (§4.6). | `serial_number` (PK, FK), `register_id` (FK), `transaction_id` (the open rental), `held_since` | Store database only | BR-11, DC-09 |
| `stock_difference` | The store database changes the stock level by quantities; when the result would be below zero it sets zero and records the missing quantity here, for a stock check by the store manager (FR-19, FR-68). The ID is made by the store database, so two registers cannot make the same one. The register does not keep this table. | `difference_id` (PK), `item_id` (FK), `register_id` (FK), `transaction_id` (FK), `missing_quantity`, `recorded_at`, `is_checked` | Store database only | FR-19, FR-68 |
| `settings` | Default tax rate, reorder threshold, currency code, timeouts that a store manager may change. Two more keys, `catalog_file_name` and `catalog_file_date`, hold the `CatalogFileInfo` of the last imported catalog export (IR-17); they are written with the catalog in the same store database transaction and copied to every register, so that no register imports the same file twice. One more key, `employee_list_max_age_hours` (whole hours, default 24), is the maximum age of the local employee list: when the HR System is not available and `register_state.employee_list_updated_at` is older, the offline login is refused (UC4 6c, Contract 17, review #70 E-6). Another key, `accounting_warning_hours` (whole hours, default 1), is the age from which a record that waits for the Accounting System gives the warning of `getAccountingQueueStatus` (FR-76). | `setting_key` (PK), `setting_value`, `updated_at` | Both. Master: store database | DR-15, BR-02, BR-04 |

**Item status and the catalog import (review #71, F-7).** The catalog import (IR-17) never changes the `status` of an item that is `RENTED`. An item that is `UNDER_MAINTENANCE` becomes `AVAILABLE` only if the import marks it as repaired (state diagram of the item status, domain_model.md §7.1).

**Stock and the catalog import (issue #74).** The catalog export file has no stock level. A product that is new in the file starts with `stock_level` 0; the stock level of a product that already exists is never changed by the import (it changes by quantities only, FR-19). A product or an item that is not in the file any more is marked `is_active = FALSE`, never deleted (DR-16).

**Item status at a rental return (W14).** When a rental return is saved, the item of the returned line becomes `AVAILABLE`, or `UNDER_MAINTENANCE` when it comes back `DAMAGED` (the store manager confirmed the damage). The store database does the same when it receives the rental return, except when another rental of the same item is still open (after a conflict, the item is with that customer). A rental line is open until a `rental_return_line` refers to it; there is no flag to update, so the rental rows are never changed (DR-04).

**Rental returned at another register (W15).** When the master data is copied down, the register also gets the rental returns of its own open rentals that were made at another register, or by the resolution of a conflict: one `pos_transaction` and its `rental_return_line`. Without them the rental would stay open in the local database and could be returned twice. The sessions of the other registers are not copied, so this copy has the session of its rental; it is not sent up, has no row in `accounting_queue`, and is never the last receipt of the register.

**Closing a rental after a conflict (W15).** The rental return `<rental>-X` belongs to the last cashier session of the register where the store manager resolves the conflict. The same rows are written in the store database and in the local database of that register, with one row of `accounting_queue`; the local rows are saved just before the store database commits, so a failure leaves the conflict open. Only the lines that are still open are closed; when there is none, only the conflict is marked as resolved. The Accounting record has the type `RETURN`, because it gives back the amounts of the record of the rental (the amounts of a `RENTAL_RETURN` are a late fee). The refund of a card rental is saved as `PENDING` before the Payment Service is called; a confirmed refund adds a `CARD_REFUNDED` row, and any other answer leaves it in the pending refunds of the register (FR-77).

### 4.2 Store, registers and sessions

| Table | Meaning | Main columns | Where | Requirements |
| --- | --- | --- | --- | --- |
| `register` | `Register` | `register_id` (PK) | Both | DC-09 |
| `customer` | `Customer`: the ID only | `customer_id` (PK) | Both | DR-18, BR-12 |
| `cashier_session` | `CashierSession` | `session_id` (PK), `register_id` (FK), `employee_id`, `start_time`, `end_time`, `opening_cash_cents`, `closing_cash_cents`, `difference_cents`, `to_review`, `is_interrupted`, `reviewed_by`, `reviewed_at`, `review_reason` | Both | DR-09, FR-74, FR-75 |

### 4.3 Transactions

| Table | Meaning | Main columns | Requirements |
| --- | --- | --- | --- |
| `pos_transaction` | `Transaction` (sale, return, rental, rental return) | `transaction_id` (PK, = receipt number), `type`, `session_id` (FK), `customer_id` (FK, rentals and rental returns), `created_at`, `subtotal_cents`, `tax_cents`, `total_cents`, `is_complete`, `tax_to_correct`, `original_transaction_id` (FK, returns), `corrects_transaction_id` (FK) | DR-03, DR-04, DR-06, DR-08 |
| `sale_line` | `SaleLineItem`: price at the moment of the sale | `transaction_id`, `line_no` (PK), `item_id` (FK), `quantity`, `unit_price_cents`, `tax_cents`, `price_overridden_by` | DR-03, DR-10 |
| `return_line` | `ReturnLineItem`: refers to one line of the original sale | `transaction_id`, `line_no` (PK), `original_transaction_id`, `original_line_no` (FK), `quantity`, `condition`, `price_paid_cents`, `refund_cents`, `refund_tax_cents` | DR-08 |
| `rental_line` | `RentalLineItem` | `transaction_id`, `line_no` (PK), `serial_number` (FK), `rental_period_days`, `rental_fee_cents`, `fee_tax_cents`, `due_date`, `deposit_cents` | DR-06, DR-20 |
| `rental_return_line` | `RentalReturn`: one row for each returned rental line | `transaction_id`, `line_no` (PK), `rental_transaction_id`, `rental_line_no` (FK), `returned_at`, `condition`, `damage_note`, `days_late`, `late_fee_cents`, `late_fee_tax_cents`, `amount_kept_cents`, `amount_due_cents`, `refund_total_cents`, `confirmed_by` | DR-07 |
| `payment` | `Payment`, `CashPayment`, `CreditCardPayment` and `CheckPayment` in one table (`tender` tells which; the columns of the other tenders are empty) | `payment_id` (PK), `transaction_id` (FK), `tender`, `amount_cents`, `paid_at`, `cash_tendered_cents`, `change_due_cents`, `card_last4`, `authorization_code`, `payment_service_transaction_id`, `payment_reference` | DR-05, DR-19 |
| `refund` | `Refund`. Written once, when the return or the rental return is saved | `refund_id` (PK), `transaction_id` (FK), `amount_cents`, `tender` | DR-08, FR-25 |
| `refund_status` | The states of a refund, one new row for each change. The current state is the row with the highest `status_no`. A card refund without an answer starts as `PENDING`; later it becomes `CARD_REFUNDED` or `NEEDS_APPROVAL` (system_interfaces.md §3.7); a cash refund has `CASH_PAID`. The approval of a cash refund (the store manager and the reason) is always in the `CASH_PAID` row, so the row of `refund` is written once (review #71, F-1). | `refund_id`, `status_no` (PK), `status`, `reference` (Payment Service reference of the card refund), `changed_at`, `approved_by` and `approval_reason` (filled only in the `CASH_PAID` row) | FR-25, FR-26, FR-55, FR-77, IR-03 |

The overdue status of a rental is not stored: it is calculated from `due_date` and the current date (DR-06). A rental line is open as long as no `rental_return_line` refers to it. The design is that the card fields are encrypted by `TransactionRepository` before they are written (AD-09, NFR-20); **release 1.0 does not do it yet**, they are plain text (release notes §5): in `payment` the `authorization_code`, `payment_service_transaction_id` and `payment_reference`, and in `refund_status` the `reference`. The pending card refunds of FR-77 are the refunds whose current state is `PENDING`.

### 4.4 Synchronisation, queue and local state

| Table | Meaning | Main columns | Where | Requirements |
| --- | --- | --- | --- | --- |
| `sync_conflict` | Two rentals of the same item that were found when an offline register sent its transactions (AD-05). For the store manager, who resolves it with `resolveRentalConflict` (review #70, E-1): the rental that has the item (`kept_transaction_id`) stays, and the other rental is closed with a new rental return (a new value `CONFLICT` of `condition`, no late fee) and a new refund of its fee and deposit in full; these are new rows, so DR-04 is kept. Who resolved it, when and why are stored. The conflict is made when the later rental is sent (`kind` `DOUBLE_RENTAL`, `conflict_id` `C-<transaction>-<line>`): the rental that was already in the store database keeps the item, and the closing transaction has the ID of the rental followed by `-X` (`R02-000001-X`). | `conflict_id` (PK), `kind`, `serial_number` (FK), `transaction_id` (FK), `other_transaction_id` (FK), `found_at`, `is_resolved`, `kept_transaction_id` (FK), `resolved_by`, `resolved_at`, `resolution_reason` | Store database only | DC-09, BR-11 |
| `accounting_queue` | The queue for the Accounting System (AD-06). A row is deleted after the acknowledgement `RECEIVED`. A record that the Accounting System refuses stays first with the status `REJECTED` and the reason (AD-06). A store manager can send it again after a correction: it keeps its `seq` (it stays first), goes back to `WAITING`, and the old payload is kept in `accounting_correction` (review #70, E-9). | `seq` (PK, the order), `transaction_id` (FK, unique), `payload`, `queued_at`, `attempts`, `last_attempt_at`, `status` (`WAITING` or `REJECTED`), `rejected_reason` | Local database only | DR-12, IR-06, IR-07 |
| `accounting_correction` | The audit of every resend of a rejected record: the old payload, the reason of the Accounting System, and who corrected it, when and why. Insert only. | `correction_id` (PK), `transaction_id` (FK), `old_payload`, `rejected_reason`, `corrected_by`, `reason`, `corrected_at` | Local database only | DR-12, IR-06, IR-07 |
| `local_hold` | The holds that this register has made on items for its open rentals (the copy of `item_hold` of the register). After a crash the register knows which holds it made: at start-up it releases the holds of rentals that are not open any more (a `HOLD_RELEASE` record in `store_sync_list`) (review #71, F-8). | `serial_number` (PK, FK), `transaction_id`, `held_since` | Local database only | BR-11, DC-09 |
| `store_sync_list` | The records waiting for the store database (AD-05), in the order made: a transaction, a cashier session (when it opens and when it closes), a new refund status, or the removal of a hold. A row is marked as sent after the store database has committed it. The `record_id` is the transaction ID, the session ID, the refund ID (all the statuses of the refund are sent) or `serialNumber\|transactionID` for a hold removal; a record that was committed but not marked is sent again without effect (`ON CONFLICT DO NOTHING`). | `seq` (PK), `kind` (`TRANSACTION`, `SESSION`, `REFUND_STATUS`, `HOLD_RELEASE`), `record_id`, `queued_at`, `sent_at` | Local database only | DC-09, DR-13 |
| `open_authorization` | A card payment that the Payment Service has authorized and whose transaction is not completed yet; it is voided at start-up after a crash (IR-15). Deleted when the transaction is saved or the authorization is voided. | `transaction_id` (PK), `payment_reference`, `created_at` | Local database only | IR-15, IR-03 |
| `employee_copy` | Local copy of the employee list of the HR System | `employee_id` (PK), `name`, `role`, `is_active`, `pin_hash`, `pin_salt`, `updated_at` | Local database only | DR-11, IR-09 |
| `register_state` | The counters for the unique IDs, the last transaction (to print the receipt again) and the time of the last synchronisation | `register_id` (PK, FK), `transaction_counter`, `customer_counter`, `last_transaction_id`, `last_synced_at`, `employee_list_updated_at` | Local database only | DR-14, DC-09 |

The open sale, rental or return of a register is saved in `pos_transaction` with `is_complete = false`, in the local database only, so that it can be recovered after a crash (FR-48, IR-15). It is sent to the store database only when it is complete. The log of failed communications (IR-10) is a file of the register, not a table.

### 4.5 Customers, sessions and stock differences that go up

Besides the transactions, the register sends to the store database (AD-05): a new `customer`, in the same store database transaction as the rental that created it; the `cashier_session`, when it opens and again when it closes or is found interrupted, so that it is in the store database before its first transaction; and a new `refund_status`. The review of a session is written directly in the store database (FR-74, FR-75), and the register gets it back with the next copy of the master data. The `stock_difference` rows are made only by the store database.

### 4.6 What the database user of the store database may do

The register connects to the store database with one user. The rule of DR-04 is kept for this user; the local database is a file of the register and has no user.

| Tables | The user of the register may |
| --- | --- |
| `pos_transaction`, `sale_line`, `return_line`, `rental_line`, `rental_return_line`, `payment`, `refund`, `refund_status` | Insert only (no update, no delete) |
| `customer` | Insert only |
| `stock_difference` | Insert, and update of `is_checked` only (a store manager checks the difference, FR-68) |
| `sync_conflict` | Insert, and update of `is_resolved`, `kept_transaction_id`, `resolved_by`, `resolved_at` and `resolution_reason` only (a store manager resolves the conflict) |
| `cashier_session` | Insert, and update when it closes and when it is reviewed; no delete |
| `item_hold` | Insert and delete |
| `item` | Update `status` (rental, rental return) |
| `product` | Update `stock_level` (by quantity); insert and update for the catalog import (IR-17); no delete |
| `settings` | Update (for a store manager request, BR-04; and the two catalog file keys at the catalog import, IR-17) |
| `register` | Read |

These are the only updates that the user may make (review #70, E-7); every other table of a completed transaction stays insert only. The rule "completed rows never change" (DR-04) is about the store database; the local database is a file of the register that deletes the acknowledged transactions after 90 days (§6, review #70, E-8).

## 5. Traceability: DR to tables

| Requirement | Tables and columns |
| --- | --- |
| DR-01 | `product` |
| DR-02 | `item.status` and `item.item_id`; the change from _Under maintenance_ to _Available_ is a store manager action |
| DR-03 | `pos_transaction`, `sale_line` (`unit_price_cents` copied at the moment of the sale), `payment` |
| DR-04 | `pos_transaction.corrects_transaction_id`; the **store database user** has no `UPDATE` or `DELETE` on the transaction tables (§4.6, AD-05) |
| DR-05 | `payment` (`cash_tendered_cents`, `change_due_cents`, `card_last4`, `authorization_code`); no column for the full card number |
| DR-06 | `pos_transaction` (type `RENTAL`), `rental_line`; overdue not stored |
| DR-07 | `rental_return_line`, `refund`, `refund_status` |
| DR-08 | `pos_transaction.original_transaction_id`, `return_line`, `refund`; the quantity already returned of a sale line is the sum of `return_line.quantity` with this `original_transaction_id` and `original_line_no` |
| DR-09 | `cashier_session` |
| DR-10 | `sale_line.price_overridden_by` |
| DR-11 | `employee_copy` |
| DR-12 | `accounting_queue` |
| DR-13 | the local database (SQLite, one database transaction for each completed transaction, AD-05); `open_authorization`, `store_sync_list` |
| DR-14 | `register_state.last_transaction_id` |
| DR-15 | `settings` (default tax rate) |
| DR-16 | `is_active` of `product` and `item`; no deletion; `customer` rows are never deleted |
| DR-17 | all `*_cents` columns |
| DR-18 | `customer` has the ID only |
| DR-19 | `payment.payment_service_transaction_id`, `payment.payment_reference` |
| DR-20 | `product.rental_fee_per_day_cents`, `product.deposit_cents` |

## 6. Currency, tax rounding and retention (SRS question 8)

- **Currency.** One currency for the whole store, set in `settings` as a currency code when the register is installed. There is no conversion (DR-17). The amounts are cents of that currency.
- **Tax rounding.** The tax is calculated and stored **per line**: the Tax Calculator returns the tax of each line (system_interfaces.md §4.1), and the POS stores it in `sale_line.tax_cents` or `rental_line.fee_tax_cents`, rounded **half up** to whole cents if the answer has more decimals. The tax of the transaction is the **sum** of the taxes of its lines, so that the receipt adds up exactly. When the default tax rate is used (IR-05), the POS calculates the same way, line by line. The deposit has no tax (SRS question 1); the late fee has the tax of the rental fee, stored in `rental_return_line.late_fee_tax_cents`.
- **Tax of a return.** The refunded tax of a return line is the stored tax of the sale line for the returned quantity: tax of the line × quantity returned ÷ quantity sold, rounded half up. The last return of a line takes what is left of the tax, so that the refunded taxes of all returns of a line add up to the tax of the sale.
- **Retention.** The accounting record is deleted after the acknowledgement (DR-12). The register deletes from its local database the transactions that the store database has acknowledged, after **90 days**: the refund period is 30 days, a rental lasts 7 days at most, and a session is reviewed within days. Only the local copy is deleted: the store database keeps the transactions (DR-04). Transactions that the store database has not acknowledged are never deleted. A rental that is still open (a `rental_line` without a `rental_return_line`) is never deleted either, however old it is: the overdue check (BR-12) and the rental return need it also when the store database is not available. The store database keeps every transaction and the POS never deletes one. The legal retention period of the accounting data (for example 7 years in many countries) has to be confirmed with the owner of the store; it concerns the store database and its backup, not the registers.

## 7. Alignment with the design class diagram (W11)

The [design class diagram](detailed_design.md) (`assets/design_classes_domain.puml`) has the attributes of the domain model v1.1. Every attribute of a domain class is a column of the table in the last column below; the table lists only what is not a column with the same name.

| Class (design class diagram) | Table and columns | Note |
| --- | --- | --- |
| `Money` (`cents`) | all `*_cents` columns | Money is an integer number of cents (§6); `Money` in the code hides it |
| `Refund.state`, `Refund.reference` | `refund_status.status`, `refund_status.reference` | The state is the row with the highest `status_no`; `refund` itself never changes (DR-04) |
| `Refund.approve(manager, reason)` | `refund_status.approved_by`, `refund_status.approval_reason` | Written in the new `CASH_PAID` row; `refund` itself never changes (DR-04) |
| `CashierSession.createSale`, `createRental`... | `pos_transaction.session_id` | The session that creates a transaction is the `session_id` of its row |
| `Register.openSession` | `cashier_session` | One row for each session; `employee_id` is the cashier of `SessionHandler.pendingCashier` at the moment the opening cash is entered |
| `CashierSession.markReviewed` | `cashier_session.reviewed_by`, `reviewed_at`, `review_reason` | Written in the store database only (AD-05) |
| `EmployeeList.lastUpdate()` | `register_state.employee_list_updated_at` | Compared with the `settings` key `employee_list_max_age_hours` (`SettingsRepository.current().employeeListMaxAge()`) for the offline login |
| `TransactionRepository.nextCustomerID()` | `register_state.customer_counter` | Register ID + counter, like the transaction ID |
| `TransactionRepository.findOpenRentalsOfCustomer`, `findOpenRentalOfItem` | `rental_line` without a row in `rental_return_line` | Local copy only; the other registers through `StoreDatabaseSync` |
| `StoreDatabaseSync.putHold`, `removeHold` | `item_hold` | Store database only |
| `CatalogSource.importCatalog(file, lastImported)`, `StoreDatabaseSync.writeCatalog(catalog, file, managerID)` | `settings` keys `catalog_file_name`, `catalog_file_date` | `CatalogFileInfo` of the last import; `managerID` is null at start-up (system_interfaces.md v0.6) |
| `Rental.hasOverdueLine(today)` | `rental_line.due_date` | |
| `AccountingQueue.markFailedAttempt` | `accounting_queue.attempts`, `last_attempt_at`, `status`, `rejected_reason` | `REJECTED` records stay first (AD-06) |

The design class diagram has no class for a table of the local state (`open_authorization`, `register_state`, `store_sync_list`, `accounting_queue`, `employee_copy`): they are used only by the repositories (`TransactionRepository`, `SessionRepository`, `EmployeeList`, `AccountingQueue`).

## 8. Open points

1. The size of the local database with 90 days of transactions has not been measured; it is checked with the performance test of NFR-01 and NFR-02 (10,000 products).
2. The data model has no table for the repair of an item (DR-02): the SRS has no function for it yet (domain model §7.5, gap 1). The pending card refund (domain model §7.5, gap 2) is covered since FR-77 by `refund_status`.
3. The columns and the keys are the logical design. Indexes, the exact column types of PostgreSQL and SQLite and the schema script are written in increment 3 (coding).
