package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CustomerResult;
import com.newera.pos.application.interfaces.HoldResult;
import com.newera.pos.application.interfaces.RentalResult;
import com.newera.pos.application.interfaces.RentalsResult;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.TransactionResult;
import com.newera.pos.domain.catalog.ItemCondition;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.RentalTotals;
import com.newera.pos.technical.external.TaxCalculatorAdapter;
import com.newera.pos.technical.external.stub.TaxCalculatorStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.storage.SqliteDatabase;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests of the use cases that need each other: the real handlers with the real SQLite repositories and the test
 * data of register R01 (a Tent and a Camping stove in stock, the kayak KY-0001 rented, the kayak KY-0002 available). Each
 * test checks what a later use case finds in the database, which the unit tests of one handler with fakes cannot show.
 * The store database knows nothing here; the same flows with the real PostgreSQL are in RegisterToStoreFlowTest.
 */
class HandlersWithSqliteTest {

    SqliteDatabase db;
    RegisterFixture register;

    @BeforeEach
    void setUp() {
        db = SqliteDatabase.inMemory();
        db.createSchema();
        db.runScript("/db/test_data_local.sql");
        register = new RegisterFixture(db, emptyStoreDatabase());
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    private static StoreDatabaseSync emptyStoreDatabase() {
        return (StoreDatabaseSync) Proxy.newProxyInstance(StoreDatabaseSync.class.getClassLoader(),
                new Class<?>[] {StoreDatabaseSync.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "findOpenRentalOfItem" -> RentalResult.notFound();
                    case "findOpenRentalsOfCustomer" -> RentalsResult.found(List.of());
                    case "findTransaction" -> TransactionResult.notFound();
                    case "findCustomer" -> CustomerResult.notFound();
                    case "putHold" -> HoldResult.HELD;
                    case "removeHold" -> null;
                    case "returnedQuantities" -> com.newera.pos.application.interfaces.QuantitiesResult.found(java.util.Map.of());
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    /** UC1 with 3 camping stoves paid in cash; answers the receipt number. */
    private String sellStoves(int quantity) {
        SaleHandler sale = register.saleHandler();
        sale.makeNewSale();
        assertEquals(LineResult.Status.ADDED, sale.enterItem("P-1002", quantity).status());
        TotalResult totals = sale.endSale();
        PaymentOutcome paid = sale.makePayment(totals.total().plus(Money.ofCents(1000)), TenderType.CASH);
        assertEquals(PaymentOutcome.Status.APPROVED, paid.status());
        return paid.receiptNumber();
    }

    // UC1 then UC2: what the sale saved is what the return finds, and a second return only finds what is left
    @Test
    void aSaleIsReturnedInTwoSteps() {
        assertEquals(10, register.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
        String receipt = sellStoves(3);
        assertEquals("R01-000003", receipt);
        assertEquals(7, register.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
        assertEquals(1, register.count("SELECT count(*) FROM accounting_queue WHERE transaction_id = 'R01-000003'"));
        assertEquals(1, register.count("SELECT count(*) FROM store_sync_list WHERE record_id = 'R01-000003' AND sent_at IS NULL"));

        // first return: 2 of the 3 stoves, resellable: back in stock, refunded in cash
        ReturnHandler first = register.returnHandler();
        first.makeNewReturn();
        SaleView view = first.findSale(receipt);
        assertEquals(SaleView.Status.FOUND, view.status());
        assertEquals(3, view.lines().get(0).quantityLeft());
        ReturnLineResult tooMany = first.enterReturnItem("P-1002", 4, ItemCondition.RESELLABLE);
        assertEquals(ReturnLineResult.Status.QUANTITY_TOO_LARGE, tooMany.status());
        assertEquals(3, tooMany.quantityLeft());
        ReturnLineResult line = first.enterReturnItem("P-1002", 2, ItemCondition.RESELLABLE);
        assertEquals(ReturnLineResult.Status.ADDED, line.status());
        ConfirmResult confirmed = first.confirmReturn();
        assertEquals(ConfirmResult.Status.SAVED, confirmed.status());
        assertEquals(RefundState.CASH_PAID, confirmed.refund());
        assertEquals(9, register.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));
        assertEquals("R01-000003", register.text("SELECT original_transaction_id FROM pos_transaction WHERE transaction_id = ?",
                confirmed.receiptNumber()));
        assertEquals(line.refundTotal().cents(), register.count("SELECT amount_cents FROM refund WHERE transaction_id = ?",
                confirmed.receiptNumber()));

        // second return, a new handler as after a restart: only 1 stove is left, and a damaged one does not go back in stock
        ReturnHandler second = register.returnHandler();
        second.makeNewReturn();
        SaleView again = second.findSale(receipt);
        assertEquals(2, again.lines().get(0).quantityReturned());
        assertEquals(1, again.lines().get(0).quantityLeft());
        assertEquals(ReturnLineResult.Status.QUANTITY_TOO_LARGE,
                second.enterReturnItem("P-1002", 2, ItemCondition.NOT_RESELLABLE).status());
        assertEquals(ReturnLineResult.Status.ADDED, second.enterReturnItem("P-1002", 1, ItemCondition.NOT_RESELLABLE).status());
        assertEquals(ConfirmResult.Status.SAVED, second.confirmReturn().status());
        assertEquals(9, register.count("SELECT stock_level FROM product WHERE item_id = 'P-1002'"));

        ReturnHandler third = register.returnHandler();
        third.makeNewReturn();
        assertEquals(0, third.findSale(receipt).lines().get(0).quantityLeft());
    }

    // UC1: a cancelled sale leaves no trace; the next sale gets a new number (a number is never used twice)
    @Test
    void aCancelledSaleSavesNothing() {
        SaleHandler sale = register.saleHandler();
        String id = sale.makeNewSale();
        sale.enterItem("P-1001", 2);
        sale.cancelSale();
        assertEquals(0, register.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(4, register.count("SELECT stock_level FROM product WHERE item_id = 'P-1001'"));
        assertEquals("R01-000004", sellStoves(1));
        assertEquals(1, register.count("SELECT count(*) FROM pos_transaction WHERE transaction_id = 'R01-000004'"));
    }

    // UC1 with the Tax Calculator down (IR-05): the default tax rate of the settings is used (8.25 % of 34.50 = 2.85), and the sale
    // is saved with tax_to_correct and goes to the store database with the same flag
    @Test
    void aSaleWithTheTaxCalculatorDownUsesTheDefaultRateAndIsMarkedToCorrect() {
        TaxCalculatorStub offline = new TaxCalculatorStub();
        offline.setOffline(true);
        SaleHandler sale = register.saleHandler(new TaxCalculatorAdapter(offline, new EventLog(), Duration.ofMillis(500)));
        String id = sale.makeNewSale();
        sale.enterItem("P-1002", 1);
        TotalResult totals = sale.endSale();
        assertTrue(totals.taxToBeCorrected());
        assertEquals(Money.ofCents(285), totals.tax());
        assertEquals(PaymentOutcome.Status.APPROVED, sale.makePayment(totals.total(), TenderType.CASH).status());
        assertEquals(1, register.count("SELECT tax_to_correct FROM pos_transaction WHERE transaction_id = ?", id));
        assertEquals(285, register.count("SELECT tax_cents FROM pos_transaction WHERE transaction_id = ?", id));
    }

    /** UC3: the customer R01-C000001 rents the kayak KY-0002 for 1 day and pays in cash; answers the rental number. */
    private String rentKayak() {
        RentalHandler rental = register.rentalHandler();
        String id = rental.makeNewRental();
        assertEquals(CustomerResult.Status.FOUND, rental.enterCustomerID("R01-C000001").status());
        RentalLineResult added = rental.enterRentalItem("KY-0002");
        assertEquals(RentalLineResult.Status.ADDED, added.status());
        assertEquals(RentalLineResult.Status.PERIOD_SET, rental.selectRentalPeriod(added.lineNumber(), 1).status());
        RentalTotals totals = rental.endRental();
        PaymentOutcome paid = rental.makePayment(totals.total().plus(Money.ofCents(1000)), TenderType.CASH);
        assertEquals(PaymentOutcome.Status.APPROVED, paid.status());
        return id;
    }

    // TC-UC5-29: UC3 then UC5: the kayak is rented, and after the return it is available and the rental is closed
    @Test
    void aRentedKayakIsReturnedInGoodCondition() {
        String rentalID = rentKayak();
        assertEquals("RENTED", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals(1, register.count("SELECT count(*) FROM rental_line WHERE serial_number = 'KY-0002'"));

        RentalReturnHandler back = register.rentalReturnHandler();
        back.makeNewRentalReturn();
        FindRentalResult found = back.findRental("KY-0002");
        assertEquals(FindRentalResult.Status.FOUND, found.status());
        assertEquals(rentalID, found.rental().rentalID());
        ConditionResult condition = back.recordCondition(ItemCondition.UNDAMAGED, null);
        assertEquals(0, condition.daysLate());
        assertEquals(Money.ofCents(10000), condition.refundTotal());          // the whole deposit
        ConfirmResult confirmed = back.confirmRentalReturn();
        assertEquals(ConfirmResult.Status.SAVED, confirmed.status());
        assertEquals(RefundState.CASH_PAID, confirmed.refund());

        assertEquals("AVAILABLE", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));

        RentalReturnHandler again = register.rentalReturnHandler();
        again.makeNewRentalReturn();
        assertEquals(FindRentalResult.Status.NO_OPEN_RENTAL, again.findRental("KY-0002").status());
        assertEquals(FindRentalResult.Status.RENTAL_NOT_OPEN, again.selectRental(rentalID).status());
    }

    // TC-UC5-30: UC3 then UC5 with a damaged kayak: only a store manager with the right PIN confirms it, and the kayak goes to maintenance
    @Test
    void aDamagedKayakNeedsAStoreManagerAndGoesToMaintenance() {
        String rentalID = rentKayak();
        RentalReturnHandler back = register.rentalReturnHandler();
        back.makeNewRentalReturn();
        back.findRental("KY-0002");
        assertEquals(ConditionResult.Status.DAMAGE_PENDING, back.recordCondition(ItemCondition.DAMAGED, "Hole in the hull").status());
        assertEquals(DamageResult.Status.NOT_APPROVED, back.confirmDamage("E-200", "0000").status());
        assertEquals(DamageResult.Status.CONFIRMED, back.confirmDamage("E-200", "9999").status());
        assertEquals(ConfirmResult.Status.SAVED, back.confirmRentalReturn().status());
        assertEquals("UNDER_MAINTENANCE", register.text("SELECT status FROM item WHERE serial_number = 'KY-0002'"));
        assertEquals("E-200", register.text("SELECT confirmed_by FROM rental_return_line WHERE rental_transaction_id = ?", rentalID));
    }

    // TC-UC5-31: UC5 with the open rental of the test data (R01-000002): found by the customer, and its kayak is free again after the return
    @Test
    void aRentalOfTheTestDataIsFoundByTheCustomerAndItsKayakIsFreeAgain() {
        RentalReturnHandler back = register.rentalReturnHandler();
        back.makeNewRentalReturn();
        OpenRentalsResult open = back.findRentalsOfCustomer("R01-C000001");
        assertEquals(1, open.rentals().size());
        assertEquals("R01-000002", open.rentals().get(0).rentalID());
        assertEquals(FindRentalResult.Status.FOUND, back.selectRental("R01-000002").status());
        assertEquals(ConditionResult.Status.CALCULATED, back.recordCondition(ItemCondition.UNDAMAGED, null).status());
        assertEquals(ConfirmResult.Status.SAVED, back.confirmRentalReturn().status());
        assertEquals("AVAILABLE", register.text("SELECT status FROM item WHERE serial_number = 'KY-0001'"));
        RentalReturnHandler next = register.rentalReturnHandler();
        next.makeNewRentalReturn();
        assertTrue(next.findRentalsOfCustomer("R01-C000001").rentals().isEmpty());       // nothing is open any more
    }
}
