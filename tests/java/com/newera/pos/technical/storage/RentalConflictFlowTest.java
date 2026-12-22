package com.newera.pos.technical.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.ManagerApproval;
import com.newera.pos.application.ManagerHandler;
import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.Employee;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.domain.store.Store;
import com.newera.pos.domain.transactions.LineTax;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.technical.external.PaymentServiceAdapter;
import com.newera.pos.technical.external.stub.CatalogSourceStub;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.external.stub.PaymentServiceStub;
import com.newera.pos.technical.logging.EventLog;
import com.newera.pos.technical.logging.MemorySystemStatusBoard;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * AD-05, QA-16 with two registers and a real PostgreSQL (skipped when there is none, see {@link StoreTestDb}): R02 rents the
 * kayak KY-0001 with a card while R01 has it rented; the store manager resolves the conflict at R01, and the card is refunded
 * by the Payment Service stub.
 */
class RentalConflictFlowTest {

    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final String REFUND = "SELECT status FROM refund_status WHERE refund_id = 'R02-000001-X-R' ORDER BY status_no DESC LIMIT 1";

    private final PaymentServiceStub paymentService = new PaymentServiceStub();
    private SqliteDatabase localA;
    private SqliteDatabase localB;
    private JdbcStoreDatabaseSync syncA;
    private SqliteTransactionRepository repoA;
    private ManagerHandler handler;

    @BeforeEach
    void setUp() {
        StoreTestDb.reset();
        localA = LocalTestDb.withTestData();
        syncA = new JdbcStoreDatabaseSync(StoreTestDb.registerConnections(), localA, "R01");
        repoA = new SqliteTransactionRepository(localA, "R01");
        SqliteEmployeeList employees = new SqliteEmployeeList(localA, "R01");
        EventLog log = new EventLog();
        handler = new ManagerHandler(new ManagerApproval(new HRSystemStub(), employees, new Store("NewEra")), syncA,
                new SqliteItemRepository(localA), employees, new SqliteAccountingQueue(localA), new CatalogSourceStub(),
                new SqliteSettingsRepository(localA), repoA,
                new PaymentServiceAdapter(paymentService, log, PaymentServiceAdapter.TIMEOUT, new MemorySystemStatusBoard()), log);
        rentTheKayakWithACardAtR02();
    }

    @AfterEach
    void tearDown() {
        if (localA != null) {
            localA.close();
        }
        if (localB != null) {
            localB.close();
        }
    }

    /** The local copy of R02 still says AVAILABLE, so the rental is possible and the store database finds the conflict. */
    private void rentTheKayakWithACardAtR02() {
        StoreTestDb.exec("UPDATE item SET status = 'AVAILABLE' WHERE serial_number = 'KY-0001'");
        localB = SqliteDatabase.inMemory();
        localB.createSchema();
        localB.ensureRegister("R02");
        JdbcStoreDatabaseSync syncB = new JdbcStoreDatabaseSync(StoreTestDb.registerConnections(), localB, "R02");
        assertTrue(syncB.copyMasterDataDown().isOk());
        new SqliteSessionRepository(localB, "R02").open(new CashierSession("R02-S0001",
                new Employee("E-100", "Test Cashier", EmployeeRole.CASHIER, true), NOW, Money.ofCents(20000)));
        SqliteTransactionRepository repoB = new SqliteTransactionRepository(localB, "R02");
        Rental rental = new Rental("R02-000001", NOW);
        rental.registerNewCustomer(repoB.nextCustomerID());
        rental.addLine(new SqliteItemRepository(localB).findItem("KY-0001").orElseThrow());
        rental.setPeriod(1, 3);
        rental.setTax(List.of(new LineTax(1, Money.ofCents(619))));
        rental.complete();
        String reference = paymentService.authorize(new PaymentRequest("R02-000001", "R02", rental.getTotal(), TenderType.CREDIT_CARD,
                "TOKEN-4242")).paymentReference();
        rental.setPayment(new CreditCardPayment(rental.getTotal(), NOW, "4242", "AUTH-7", reference));
        repoB.saveCompleted(rental, rental.createAccountingRecord());
        assertTrue(syncB.sendWaitingRecordsUp().isOk());
    }

    private StoreResult resolve() {
        return handler.resolveRentalConflict("C-R02-000001-1", "E-200", "9999", "R01 has the kayak");
    }

    // TC-UC4-210: two registers: the card is refunded and the result reaches the store database
    @Test
    void theCardOfTheClosedRentalIsRefundedAndTheResultReachesTheStoreDatabase() {
        assertEquals(StoreResult.OK, resolve());
        assertEquals("CARD_REFUNDED", LocalTestDb.text(localA, REFUND));
        assertTrue(repoA.findPendingRefunds(10, 0).isEmpty());
        assertEquals("PENDING", StoreTestDb.text(REFUND));                 // until the next sending
        assertTrue(syncA.sendWaitingRecordsUp().isOk());
        assertEquals("CARD_REFUNDED", StoreTestDb.text(REFUND));
        assertEquals(1, LocalTestDb.count(localA, "SELECT count(*) FROM accounting_queue WHERE transaction_id = 'R02-000001-X'"));
    }

    // TC-UC4-211: Payment Service down: the conflict is resolved and the refund is a pending refund of the register
    @Test
    void whenThePaymentServiceIsDownTheConflictIsResolvedAndTheRefundIsAPendingRefundOfTheRegister() {
        paymentService.setOffline(true);
        assertEquals(StoreResult.OK, resolve());
        List<PendingRefund> pending = repoA.findPendingRefunds(10, 0);
        assertEquals(1, pending.size());
        assertEquals("R02-000001-X", pending.get(0).transactionID());
        assertEquals("RENTAL_RETURN", pending.get(0).kind());              // S-02 opens S-09 with it
        assertEquals(Money.ofCents(18119), pending.get(0).amount());
        assertEquals(RefundState.PENDING, repoA.findRefund("R02-000001-X").orElseThrow().state());
    }
}
