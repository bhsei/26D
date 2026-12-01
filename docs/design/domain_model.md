# Domain Model – NewEra POS

| | |
| --- | --- |
| **Maintainer** | Borja Nicolás |
| **Version** | 1.1 (reviews #70 and #71: a refund of unknown result stays pending, catalog import and item status, rental with several lines, conflict of two rentals; aligned with the design class diagram, data model v1.1 and SRS v1.4) |
| **Last updated** | W12 |
| **Part of** | Increment 2 (Design), input to the SRS section 3.5, the [system sequence diagram](system_sequence_diagrams.md) and the [operation contracts](operation_contracts.md) |

> **Status: v1.1 (W12, 1 Dec).** The baseline v1.0 of 26 Nov changes after the reviews of Teams E and F (#70, #71): §7.1 (catalog import and item status), §7.2 (rental lines and conflict of two rentals), §7.4 (refund with an unknown result) and §7.5.

## 1. Purpose

The domain model shows the **concepts of the store's world** that NewEra POS must know about, their attributes and how they are related. It is a conceptual model: it describes things of the domain (a sale, a product description, a rental), not software classes, and it has no operations. It is drawn from the [fully dressed use cases](../requirements/SRS.md) UC1–UC5, the [glossary](../requirements/glossary.md) and the business rules BR-01 to BR-14, and it will be the starting point of the design class diagram in W11.

Names follow the glossary. The names used in the [operation contracts](operation_contracts.md) of UC1 (Sale, SaleLineItem, ProductDescription, CashierSession, Payment, AccountingRecord and their attributes) are kept exactly, so that the contracts do not need to change.

## 2. Diagram

![NewEra POS domain model](../../assets/domain_model.png)

*Editable source: [`assets/domain_model.puml`](../../assets/domain_model.puml) (PlantUML). A name starting with `/` is a derived attribute.*

## 3. Concepts

| Concept | Meaning | Main attributes | Source |
| --- | --- | --- | --- |
| **Store** | The store that owns the registers, the catalog and the employees. | `name`, `defaultTaxRate` | BR-02 |
| **Register** | A physical POS terminal. | `registerID` | UC4 |
| **Employee** | A person of the HR System. The role decides what he or she may do. A cashier and a store manager are employees with a different `role`. | `employeeID`, `name`, `role`, `isActive` | UC4, BR-04, BR-13 |
| **CashierSession** | Period in which one employee works at one register; every transaction belongs to a session. | `sessionID`, `startTime`, `endTime`, `openingCash`, `closingCash`, `difference`, `toReview`, `isInterrupted`, `reviewedAt`, `reviewReason` | UC4, BR-13 |
| **ProductCatalog** | All product descriptions of the store. | – | glossary |
| **ProductDescription** | A product type: what the scanned item identifier refers to. It holds the stock level; a rentable product also has its fee per day and deposit. | `itemID`, `name`, `price`, `stockLevel`, `reorderThreshold`, `/needsReorder`, `isRentable`, `rentalFeePerDay`, `deposit` | UC1, BR-03, BR-09, UC3 |
| **Item** | One physical unit of a rentable product, identified by its serial number. Items that are only sold are not modelled one by one: they are counted by `stockLevel`. | `serialNumber`, `status` | UC3, BR-11 |
| **Customer** | Person who rents (stakeholder, not an actor). Only the data needed to find open and overdue rentals is kept. | `customerID` | UC3, UC5, BR-12 |
| **Transaction** (abstract) | General term for a sale, return, rental or rental return. | `receiptNumber`, `dateTime`, `subtotal`, `tax`, `total`, `isComplete`, `taxToBeCorrected` | glossary, BR-01, BR-02 |
| **Sale** | The customer buys items (UC1). | `isPaid` | UC1 |
| **SaleLineItem** | One line of a sale. The price is copied from the product description when the item is entered, so a later price change does not change a completed sale. | `quantity`, `unitPrice`, `/lineSubtotal` | BR-03, BR-04 |
| **Return** | The customer brings back items of an earlier sale (UC2). | `refundTotal` | UC2, BR-07, BR-08 |
| **ReturnLineItem** | One returned line of the original sale. | `quantity`, `condition`, `refundAmount` | UC2 |
| **Rental** | The customer takes one or more items for a period (UC3). | `rentalDate`, `isPaid`, `/depositTotal` | UC3, BR-10 |
| **RentalLineItem** | One rented item with its period, fee, due date and deposit. | `rentalPeriodDays`, `rentalFee`, `dueDate`, `deposit`, `/isOverdue` | UC3, BR-12 |
| **RentalReturn** | The item of one rental line comes back (UC5), with its condition, the late fee and the amount kept from the deposit. | `returnDate`, `condition`, `damageNote`, `daysLate`, `lateFee`, `lateFeeTax`, `amountKept`, `amountDue`, `refundTotal` | UC5, BR-10, BR-11 |
| **Payment** (abstract) | Money received in one tender: **CashPayment** (`amountTendered`, `changeDue`, BR-06), **CreditCardPayment** (last 4 digits, authorization code and payment reference, BR-05, DR-19) and **CheckPayment** (*Could*, authorized by the Payment Service). | `amount`, `dateTime` | UC1, UC3, BR-05, BR-06 |
| **Refund** | Money paid back for a return or a rental return, in the tender of the original payment. | `amount`, `tender`, `reference` (the approval of a cash refund is the association Refund – Employee, recorded with the reason when the state becomes CASH_PAID, §7.4; review #71, F-1) | BR-08, UC5 |
| **Receipt** | Printed record of a transaction; it can be printed again. | `number`, `printedAt` | FR-16, FR-17 |
| **AccountingRecord** | The record of a completed transaction sent, or queued to be sent, to the Accounting System. The transaction ID lets the Accounting System ignore a record that arrives twice. | `transactionID`, `status`, `queuedAt`, `sentAt` | BR-14, IR-06, IR-07 |

**Enumeration types** (not drawn): `ItemStatus` = Available, Rented, UnderMaintenance (*Reserved* was removed in W08, review #50, B-D03: no use case reserves an item); `ItemCondition` = Undamaged, Damaged; `TenderType` = Cash, CreditCard, Check; `EmployeeRole` = Cashier, StoreManager; `RecordStatus` = Waiting, Rejected (a record is deleted after the acknowledgement, DR-12; a `Rejected` one stays first with its reason, AD-06).

The four external systems (Payment Service, Tax Calculator, Accounting System, HR System) are actors and are **not** part of the domain model. Their data appears here only as attributes (`authorizationCode`, `tax`, `AccountingRecord`, `Employee`).

## 4. Associations and multiplicities

| Association | Multiplicity | Why |
| --- | --- | --- |
| Store – Register | 1 – 1..* | A store has one or more registers. |
| Store – ProductCatalog, Store – Employee | 1 – 1, 1 – * | One catalog; the store employs many people. |
| Register – CashierSession | 1 – * | A register has many sessions, one after the other (UC4 precondition: only one open at a time). |
| Employee – CashierSession | 1 – * | A session belongs to exactly one cashier (BR-13). |
| CashierSession – Employee | * – 0..1 | The store manager who reviewed a session marked as to review (FR-75, with `reviewedAt` and `reviewReason`). |
| CashierSession – Transaction | 1 – * | Every transaction is made inside one session (FR-01, FR-30, FR-50). |
| ProductCatalog – ProductDescription | 1 – * | The catalog contains the descriptions. |
| ProductDescription – Item | 1 – * | Many units (serial numbers) share one description. |
| Sale – SaleLineItem | 1 – 1..* | A sale has at least one line (contract of endSale). |
| SaleLineItem – ProductDescription | * – 1 | Each line records the sale of one product. |
| SaleLineItem – Employee | * – 0..1 | The store manager who approved a price override (BR-04, FR-06). |
| Return – Sale | * – 1 | A return refers to the original sale (BR-07). |
| Return – ReturnLineItem – SaleLineItem | 1 – 1..*, * – 1 | Each returned line refers to a line of the original sale. |
| Rental – Customer | * – 1 | Needed to find overdue rentals (BR-12). |
| Rental – RentalLineItem | 1 – 1..* | See open question 3. |
| RentalLineItem – Item | * – 1 | An item can be rented many times, one after the other (BR-11). |
| RentalReturn – RentalLineItem | 0..1 – 1 | A rented line is closed by at most one return. |
| Transaction – Payment | 1 – 0..1 | One tender for each sale or rental (BR-18, decided in W09); until it is paid, the transaction has no payment. A return has no payment but a refund. A rental return has one only when the customer pays the amount still due (UC5 ext. 7b). |
| Return / RentalReturn – Refund | 1 – 0..1 | Not every rental return has a refund (damaged item). |
| RentalReturn – Employee | * – 0..1 | The store manager who confirmed the damage (FR-52, UC5 6a). |
| Refund – Employee | * – 0..1 | The store manager who approved a cash refund instead of a card or check refund (FR-25, UC2 9b2a, 9c). |
| Transaction – Receipt | 1 – * | One receipt, reprints possible (FR-17). |
| Transaction – AccountingRecord | 1 – 0..1 | Created when the transaction is completed (BR-14). |

## 5. Alignment with the operation contracts and the SRS

- **Contracts of UC1** (Josué): every class and attribute they use exists with the same name: `Sale.isComplete`, `subtotal`, `tax`, `total` (inherited from `Transaction`), `Sale.isPaid`, `SaleLineItem.quantity`, `Payment.amount`, `ProductDescription.stockLevel`. `makePayment(amount, tenderType)` creates a `CashPayment`, `CreditCardPayment` or `CheckPayment` according to the tender type; I propose the contract uses `TenderType` instead of `String`.
- **Contracts of UC2, UC4 and UC5** (version 0.5, W09): the attributes that Contracts 7, 9, 16 to 28 use and the model did not have are now in the model: `CashierSession.closingCash`, `difference`, `toReview`, `isInterrupted`; `Rental.isPaid`; `RentalReturn.amountDue`; `ReturnLineItem.condition`; `Refund.isApproved` and `approvalReason`. The store manager who confirms a damage or approves a cash refund is an association with `Employee` (as for the price override), so the contracts' `confirmedByID` and `approvedByID` are the `employeeID` at the end of that association. Two names still differ and are proposed to the owner of the contracts: Contracts 26 to 28 write `RentalReturn.refund`, the model has `refundTotal` (as `Return.refundTotal`); and the log entry of the drawer opening (IR-14, Contracts 19 and 20) is an entry of the `EventLog` and is not a domain concept, so it is not modelled here.
- **Review of a session (version 0.7, W09):** for `confirmSessionReview(sessionID, managerID, pin, reason)` (FR-74, FR-75; Contract 29 of Josué) the model has `CashierSession.sessionID`, `reviewedAt` and `reviewReason`, and the association *reviewed by* with `Employee` (so `managerID` is the `employeeID` at its end). The PIN is only checked and never stored (NFR-08, AD-09).
- **SRS**: the glossary terms *customer ID*, *item list*, *rental receipt* and *item condition* are missing (see review of the SRS); here they are `Customer.customerID`, the set of `Item`, `Receipt` of a rental and `RentalReturn.condition`. The SRS section 3.5 is derived from this model.

## 6. Decisions and open questions

**Changes in version 0.2 (W08, review #50).** `ItemStatus` no longer has *Reserved*, and an item that is under maintenance becomes *Available* again when a store manager confirms it (SRS DR-02; B-D03). `CreditCardPayment` has the new attribute `paymentReference` (the transaction ID and reference number that the Payment Service returns), which a card refund needs (SRS DR-19; B-D05). The data of the store is kept in one store database shared by all registers, with a local copy and queue in each register (SRS DC-09; B-D01); this is a design decision and does not change the concepts. The state diagrams of the item status and of the rental are in section 7 (W09).

1. **Transaction as a generalization.** Sale, Return, Rental and RentalReturn share the same attributes (date, totals, session, payments, receipt, accounting record), so they are subclasses of the abstract `Transaction`, the term the glossary already uses.
2. **Items are modelled only when they are rented.** A sold product is only a stock level; a rentable unit needs an identity because it has a status (BR-11). Whether rented items count in the stock level for BR-09 is still open (glossary, open question 5).
3. **Several items per rental?** I use 1..* rental line items (as the NextGen case does). The SRS lists it as open; if the answer is "one item", the multiplicity changes to 1.
4. **Customer data.** Only `customerID` is shown. How customers are registered and which personal data is stored (NFR-12, data protection) is open (UC3 open issue).
5. **Late fee and deposit.** The attributes `lateFee`, `lateFeeTax` and `amountKept` of `RentalReturn` follow the working assumptions of UC5 (late fee taxed, deposit not taxed); they change if the team decides otherwise.
6. **One tender (decided in W09).** BR-18: a sale or a rental is paid with one tender, so the multiplicity Transaction–Payment is 1 – 0..1 and not 1 – *. A customer who cannot pay the whole total with one tender pays it with another one.
7. **Opening cash and logout.** `endTime` of the session is filled only if the team adds a way to end the session (see the review of the SRS: no function ends a cashier session).

## 7. State diagrams (W09, W11)

The state diagrams show how the **status of an item**, the **life of a rental**, the **cashier session** and the **refund** of a return change, and which use case or requirement causes each change. The first two answer the review findings B-D03 and B-D19 (review #50) and use the names of this model (`Item.status`, `Rental`, `RentalReturn`); the other two (W11) use the names of the system API ([system interfaces](system_interfaces.md) §3.7) and of the data model (`refund_status`). Their source is the SRS: DR-02, DR-06, DR-07, DR-09, UC2 to UC5, FR-25, FR-26, FR-55, FR-60 to FR-63, FR-74, FR-75, FR-77 and the business rules BR-11, BR-12, BR-15, BR-16 and BR-17.

### 7.1 Status of an item

![State diagram of the status of a rentable item](../../assets/state_item_status.png)

*Editable source: [`assets/state_item_status.puml`](../../assets/state_item_status.puml) (PlantUML).*

| Transition | Caused by | Requirement |
| --- | --- | --- |
| Available → Rented | A rental is paid and saved (UC3 step 15) | FR-38, BR-11 |
| Rented → Available | A rental return of an undamaged item is confirmed (UC5 step 10) | FR-57 |
| Rented → Under maintenance | A rental return of a damaged item is confirmed, with the damage confirmed by a store manager (UC5 ext. 6a) | FR-52, FR-57 |
| Under maintenance → Available | The next catalog import marks the item as repaired (IR-17); the import never changes an item that is *Rented* (review #71, F-7); an operation of the store manager is left for increment 3 (review #69) | DR-02, IR-17 |

### 7.2 Life of a rental

![State diagram of a rental](../../assets/state_rental.png)

*Editable source: [`assets/state_rental.puml`](../../assets/state_rental.puml) (PlantUML).*

A rental is **not saved** while it is being created: it exists from the payment (UC3 step 15). *Overdue* is **calculated** from the due date and the current date and is not stored (DR-06); a customer with an overdue rental cannot start a new rental (BR-12). The rental changes to *Return in progress* when the Cashier identifies it in UC5 step 5 (`findRental` or `selectRental`), not at `makeNewRentalReturn()`, when no rental is known yet. A rental return that is cancelled or interrupted by a failure leaves the rental as it was (UC5 ext. 8a and \*a): *Open*, or *Overdue* if the due date has passed (BR-12 still applies). When the Payment Service does not answer and the refund status is not known, the rental return is saved and the rental is closed with the refund *pending* (UC5 ext. 9b2b); it leaves that state when the refund is confirmed or paid in cash after approval (§7.4, FR-77).

A rental can have **several lines**, one item each. A rental return is for one line: the line is closed, and the rental changes to *Closed* only when no open line is left (UC5, review #71, F-3); with an open line left, the rental stays *Open* or *Overdue*, and a pending refund is still listed (FR-77). Two rentals of the same item made at registers without a connection (AD-05) are a *conflict*: a store manager resolves it, the rental that has the item stays and the other rental changes to *Closed* with a full refund of its fee and deposit (review #70, E-1). QA-16 (only one rental of an item succeeds) holds while the register is connected to the store database.

### 7.3 Cashier session

![State diagram of a cashier session](../../assets/state_cashier_session.png)

*Editable source: [`assets/state_cashier_session.puml`](../../assets/state_cashier_session.puml) (PlantUML).*

| Transition | Caused by | Requirement |
| --- | --- | --- |
| (start) → Open | A valid cashier logs in and enters the opening cash (UC4 steps 6 to 9) | FR-47, DR-09 |
| Open → Closing | The cashier closes the session; refused while a sale, return, rental or rental return of the session is open | FR-60 |
| Closing → Closed | The closing cash is valid and the difference is 5.00 or less; the end time is recorded | FR-61 to FR-63, BR-17 |
| Closing → Closed, to review | The difference is larger than 5.00, plus or minus | FR-74, BR-17 |
| Closed, to review → Reviewed | A store manager enters the reason and confirms the review (needs the store database) | FR-75, Contract 29 |
| Open or Closing → Interrupted | A failure; found at the next start-up, which sets the end time and records no closing cash | FR-63, Contract 16 |

An interrupted session has no closing cash and no difference, so it is never *to review*. Only one session is open on a register, and every transaction refers to exactly one session (DR-09).

### 7.4 Refund of a return or a rental return

![State diagram of a refund](../../assets/state_card_refund.png)

*Editable source: [`assets/state_card_refund.puml`](../../assets/state_card_refund.puml) (PlantUML).*

The states in capitals are the values of `refund_status.status` and of the `refund` field of the system API; each change is a new row of `refund_status`, and the row of the refund itself never changes (DR-04). The diagram is the same for UC2 and UC5 (ext. 9a to 9c).

| Transition | Caused by | Requirement |
| --- | --- | --- |
| Choosing the tender → CASH_PAID | The original transaction was paid in cash; the drawer opens | FR-25, IR-14 |
| Choosing the tender → Sending the card refund | The original transaction was paid by credit card | FR-26 |
| Sending → CARD_REFUNDED | The Payment Service approves the refund; its reference is recorded | FR-26 |
| Sending → NEEDS_APPROVAL | The Payment Service declines the refund (no cash is paid) | FR-25 |
| Sending → Asking the refund status | The Payment Service does not answer within 10 s | FR-26, AD-07 |
| Asking → CARD_REFUNDED | The status is *approved* | FR-26 |
| Asking → NEEDS_APPROVAL | The Payment Service confirms that the refund was refused and will not be made (*declined*) | FR-25, FR-55 |
| Asking → PENDING | The status is *processing*, or there is no answer: the result is not known, nothing is paid and an unknown result never leads to cash | FR-26, FR-55 |
| PENDING → Asking | The cashier asks for the status again from the list of pending refunds | FR-77 |
| (check) → NEEDS_APPROVAL | The original transaction was paid by check: cash only with approval | FR-25 |
| NEEDS_APPROVAL → CASH_PAID | A store manager approves a cash refund; the manager and the reason are recorded in this row of `refund_status` (the row of the refund itself does not change) | FR-25, FR-55 |
| NEEDS_APPROVAL → Discarded | The store manager does not approve, and the return is not yet saved (UC2 ext. 8a) | UC2 ext. 9b2a |

Cash is paid only after a failure that the Payment Service confirms; an unknown or unfinished refund stays PENDING (reviews #70 and #71, E-3 and F-1). A return that is already saved (the pending case) stays in NEEDS_APPROVAL until a store manager approves the cash refund from the *pending refund* mode of S-07 or S-09. The refund is never paid twice, because every request uses the same transaction ID (AD-07).

### 7.5 Gaps found in the SRS

Drawing the diagrams showed three points that the SRS did not cover. Point 2 is closed since SRS v1.3 (FR-77); points 1 and 3 are still open.

1. **Repair of an item.** DR-02 says that a store manager confirms the change from *Under maintenance* to *Available*, but no functional requirement describes this function. Until it exists, the item becomes *Available* when the next catalog import marks it as repaired (IR-17, review #71, F-7); the operation of the store manager is left for increment 3 (review #69).
2. ~~**Pending refund.**~~ Closed (SRS v1.3, FR-77, W10): the cashier asks the Payment Service again for the status of a pending refund; if it turns out to have failed, a store manager approves a cash refund (FR-25, FR-55). The state diagram of the refund (§7.4) shows it.
3. **Item that is never returned.** The SRS keeps it as an open point (section 3.5): the item stays *Rented* and the rental stays *Overdue*, so the customer is blocked (BR-12) and the deposit is not settled. The status transitions of a lost or stolen item depend on the answer of the store manager (interview before W11).
