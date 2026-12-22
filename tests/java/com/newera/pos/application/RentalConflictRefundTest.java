package com.newera.pos.application;

import static com.newera.pos.application.Uc4Fakes.answers;
import static com.newera.pos.application.Uc4Fakes.fake;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.AccountingQueue;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.application.interfaces.ConflictResolution;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.ItemRepository;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.RefundRecord;
import com.newera.pos.application.interfaces.RefundRequest;
import com.newera.pos.application.interfaces.StoreDatabaseSync;
import com.newera.pos.application.interfaces.StoreResult;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.store.Store;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The card refund of a rental that a conflict closed ({@link ManagerHandler#resolveRentalConflict}; IR-02, IR-03, FR-55, FR-77). */
class RentalConflictRefundTest {

    private static final Money AMOUNT = Money.ofCents(18119);

    private ConflictResolution resolution;
    private PaymentResult refundAnswer;
    private PaymentResult statusAnswer;
    private List<String> calls;
    private ManagerHandler handler;

    @BeforeEach
    void setUp() {
        calls = new ArrayList<>();
        resolution = ConflictResolution.resolved(new RefundRequest("R02-000001-X", "PAY-REF-1", AMOUNT));
        StoreDatabaseSync sync = fake(StoreDatabaseSync.class, answers("resolveRentalConflict", a -> resolution));
        PaymentService payment = fake(PaymentService.class, answers(
                "refund", a -> { calls.add("refund " + ((RefundRequest) a[0]).transactionID() + "/" + ((RefundRequest) a[0]).paymentReference()); return refundAnswer; },
                "refundStatus", a -> { calls.add("status " + a[0]); return statusAnswer; }));
        TransactionRepository transactions = fake(TransactionRepository.class, answers(
                "findRefund", a -> Optional.of(new RefundRecord(a[0] + "-R", (String) a[0], "RENTAL_RETURN", TenderType.CREDIT_CARD, AMOUNT,
                        RefundState.PENDING, null)),
                "addRefundStatus", a -> { calls.add("saved " + a[0] + "/" + a[1] + "/" + a[2]); return null; }));
        handler = new ManagerHandler(new ManagerApproval(new Uc4Fakes.FakeHR(), new Uc4Fakes.FakeEmployeeList(), new Store("NewEra")), sync,
                fake(ItemRepository.class, answers()), fake(EmployeeList.class, answers()), fake(AccountingQueue.class, answers()),
                fake(CatalogSource.class, answers()), new Uc4Fakes.FakeSettings(), transactions, payment, new Uc4Fakes.RecordingLog());
    }

    private StoreResult resolve() {
        return handler.resolveRentalConflict("C-R02-000001-1", "E-200", "9999", "R01 has the kayak");
    }

    // TC-UC4-206: the refund approved by the Payment Service becomes CARD_REFUNDED
    @Test
    void aConfirmedRefundIsSavedWithItsReference() {
        refundAnswer = PaymentResult.approved("RFND1", "PAY-REF-1", null);
        assertEquals(StoreResult.OK, resolve());
        assertEquals(List.of("refund R02-000001-X/PAY-REF-1", "saved R02-000001-X-R/CARD_REFUNDED/PAY-REF-1"), calls);
    }

    // TC-UC4-207: no answer: the status is asked once with the same ID
    @Test
    void withoutAnAnswerTheResultIsAskedOnceWithTheSameTransactionID() {
        refundAnswer = PaymentResult.notAvailable("timeout");
        statusAnswer = PaymentResult.approved("RFND1", "PAY-REF-1", null);
        assertEquals(StoreResult.OK, resolve());
        assertEquals(List.of("refund R02-000001-X/PAY-REF-1", "status R02-000001-X", "saved R02-000001-X-R/CARD_REFUNDED/PAY-REF-1"), calls);
    }

    // TC-UC4-208: an unknown or refused refund stays PENDING (FR-77)
    @Test
    void anUnknownOrRefusedRefundStaysPendingAndTheConflictIsResolved() {
        refundAnswer = PaymentResult.notAvailable("timeout");
        statusAnswer = PaymentResult.processing();
        assertEquals(StoreResult.OK, resolve());
        refundAnswer = PaymentResult.declined("card closed");
        assertEquals(StoreResult.OK, resolve());
        assertTrue(calls.stream().noneMatch(c -> c.startsWith("saved")));
    }

    // TC-UC4-209: no card refund for a cash rental or for a conflict that was not resolved
    @Test
    void aCashRentalOrAConflictThatIsNotResolvedDoesNotCallThePaymentService() {
        resolution = ConflictResolution.resolved(null);
        assertEquals(StoreResult.OK, resolve());
        resolution = ConflictResolution.refused(StoreResult.NOT_TO_REVIEW);
        assertEquals(StoreResult.NOT_TO_REVIEW, resolve());
        assertTrue(calls.isEmpty());
    }
}
