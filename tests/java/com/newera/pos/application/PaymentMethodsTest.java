package com.newera.pos.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.newera.pos.application.interfaces.CardReadResult;
import com.newera.pos.application.interfaces.CardToken;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.PaymentRequest;
import com.newera.pos.application.interfaces.PaymentResult;
import com.newera.pos.application.interfaces.PaymentService;
import com.newera.pos.application.interfaces.TransactionRepository;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.payments.CashPayment;
import com.newera.pos.domain.payments.CheckPayment;
import com.newera.pos.domain.payments.CreditCardPayment;
import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.Sale;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit tests of the payment methods (AD-08, Contract 4, dsd_uc1_makePayment). */
class PaymentMethodsTest {

    static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** A sale of 10.00, ended, without tax. */
    static Sale endedSale() {
        Sale sale = new Sale("R01-000007", NOW);
        sale.addLineItem(new ProductDescription("P-1", "Tape", Money.ofCents(1000), 5, 1, false, null, null), 1);
        sale.applyDefaultTaxRate(BigDecimal.ZERO);
        sale.complete();
        return sale;
    }

    /** Payment Service that gives the next answer of its list and records the requests and the voids. */
    static class FakePaymentService implements PaymentService {
        final List<PaymentResult> answers = new ArrayList<>();
        final List<PaymentRequest> requests = new ArrayList<>();
        final List<String> voided = new ArrayList<>();
        final List<com.newera.pos.application.interfaces.RefundRequest> refunds = new ArrayList<>();
        final List<PaymentResult> refundAnswers = new ArrayList<>();
        final List<String> statusChecks = new ArrayList<>();
        final List<PaymentResult> statusAnswers = new ArrayList<>();

        @Override
        public PaymentResult authorize(PaymentRequest request) {
            requests.add(request);
            return answers.remove(0);
        }

        @Override
        public PaymentResult refund(com.newera.pos.application.interfaces.RefundRequest request) {
            refunds.add(request);
            return refundAnswers.remove(0);
        }

        @Override
        public PaymentResult refundStatus(String transactionID) {
            statusChecks.add(transactionID);
            return statusAnswers.remove(0);
        }

        @Override
        public PaymentResult voidAuthorization(String transactionID) {
            voided.add(transactionID);
            return PaymentResult.approved(null, null, null);
        }
    }

    static final CardToken CARD = new CardToken("tok-123", "4242", null);

    static TransactionRepository repoRecordingAuthorizations(List<String> saved) {
        return SaleHandlerTest.fake(TransactionRepository.class, Map.of(
                "saveOpenAuthorization", args -> {
                    saved.add(args[0] + "/" + args[1]);
                    return null;
                }));
    }

    // TC-UC1-10: cash: payment of the total, change due, the drawer opens for the cashier (FR-10, IR-14)
    @Test
    void cash() {
        List<String> openings = new ArrayList<>();
        CashPaymentMethod cash = new CashPaymentMethod((reason, employeeID) -> {
            openings.add(reason + "/" + employeeID);
            return DrawerStatus.OPENED;
        }, () -> "C7", CLOCK);
        Sale sale = endedSale();
        PaymentOutcome outcome = cash.pay(sale, Money.ofCents(2000));
        assertTrue(outcome.isApproved());
        assertEquals(Money.ofCents(1000), outcome.changeDue());
        assertEquals(DrawerStatus.OPENED, outcome.drawerStatus());
        assertEquals(List.of(DrawerReason.CASH_PAYMENT + "/C7"), openings);
        CashPayment payment = (CashPayment) sale.getPayment();
        assertEquals(Money.ofCents(1000), payment.getAmount());
        assertEquals(Money.ofCents(2000), payment.getAmountTendered());
    }

    // IR-14: a drawer that does not open does not stop the payment
    @Test
    void cashWithJammedDrawer() {
        CashPaymentMethod cash = new CashPaymentMethod((reason, employeeID) -> DrawerStatus.ERROR, () -> "C7", CLOCK);
        Sale sale = endedSale();
        PaymentOutcome outcome = cash.pay(sale, Money.ofCents(1000));
        assertTrue(outcome.isApproved());
        assertEquals(DrawerStatus.ERROR, outcome.drawerStatus());
        assertTrue(sale.isPaid());
    }

    // TC-UC1-11: card approved: the token goes only to the Payment Service, the open authorization is kept (IR-15)
    @Test
    void cardApproved() {
        FakePaymentService service = new FakePaymentService();
        service.answers.add(PaymentResult.approved("AUTH1", "REF1", "4242"));
        List<String> saved = new ArrayList<>();
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(() -> CardReadResult.ok(CARD), service,
                repoRecordingAuthorizations(saved), "R01", CLOCK);
        Sale sale = endedSale();
        PaymentOutcome outcome = card.pay(sale, Money.ofCents(1000));
        assertTrue(outcome.isApproved());
        assertEquals("4242", outcome.last4());
        assertEquals("AUTH1", outcome.authorizationCode());
        PaymentRequest request = service.requests.get(0);
        assertEquals("R01-000007", request.transactionID());
        assertEquals("R01", request.registerID());
        assertEquals("tok-123", request.cardToken());
        assertFalse(request.toString().contains("tok-123"));
        assertEquals(List.of("R01-000007/REF1"), saved);
        assertEquals("REF1", ((CreditCardPayment) sale.getPayment()).getPaymentReference());
    }

    // TC-UC1-12: 9b1a, the card cannot be read: no call to the Payment Service, no payment
    @Test
    void cardNotRead() {
        FakePaymentService service = new FakePaymentService();
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(CardReadResult::error, service,
                repoRecordingAuthorizations(new ArrayList<>()), "R01", CLOCK);
        Sale sale = endedSale();
        assertEquals(PaymentOutcome.Status.CARD_NOT_READ, card.pay(sale, Money.ofCents(1000)).status());
        assertTrue(service.requests.isEmpty());
        assertNull(sale.getPayment());
        card.giveUp(sale);
        assertTrue(service.voided.isEmpty());
    }

    // TC-UC1-13: 9b2a declined, no payment and nothing to void
    @Test
    void cardDeclined() {
        FakePaymentService service = new FakePaymentService();
        service.answers.add(PaymentResult.declined("insufficient funds"));
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(() -> CardReadResult.ok(CARD), service,
                repoRecordingAuthorizations(new ArrayList<>()), "R01", CLOCK);
        Sale sale = endedSale();
        PaymentOutcome outcome = card.pay(sale, Money.ofCents(1000));
        assertEquals(PaymentOutcome.Status.DECLINED, outcome.status());
        assertEquals("insufficient funds", outcome.reason());
        assertNull(sale.getPayment());
        card.giveUp(sale);
        assertTrue(service.voided.isEmpty());
    }

    // TC-UC1-14: 9b2b no answer: the retry uses the same transaction ID; giving up voids the authorization (AD-07)
    @Test
    void cardNotAvailableThenGivenUp() {
        FakePaymentService service = new FakePaymentService();
        service.answers.add(PaymentResult.notAvailable("timeout"));
        service.answers.add(PaymentResult.notAvailable("timeout"));
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(() -> CardReadResult.ok(CARD), service,
                repoRecordingAuthorizations(new ArrayList<>()), "R01", CLOCK);
        Sale sale = endedSale();
        assertEquals(PaymentOutcome.Status.NOT_AVAILABLE, card.pay(sale, Money.ofCents(1000)).status());
        assertEquals(PaymentOutcome.Status.NOT_AVAILABLE, card.pay(sale, Money.ofCents(1000)).status());
        assertEquals(service.requests.get(0).transactionID(), service.requests.get(1).transactionID());
        card.giveUp(sale);
        assertEquals(List.of("R01-000007"), service.voided);
    }

    // Check approved (IR-16)
    @Test
    void check() {
        FakePaymentService service = new FakePaymentService();
        service.answers.add(PaymentResult.approved("CHK9", "REF9", null));
        CheckPaymentMethod check = new CheckPaymentMethod(service, "R01", CLOCK);
        Sale sale = endedSale();
        assertTrue(check.pay(sale, Money.ofCents(1000)).isApproved());
        assertEquals(TenderType.CHECK, service.requests.get(0).tender());
        assertNull(service.requests.get(0).cardToken());
        assertEquals("CHK9", ((CheckPayment) sale.getPayment()).getAuthorizationCode());
    }

    // TC-UC2-46: 9c a check is never sent back: its refund waits for a store manager, no call to the Payment Service
    @Test
    void checkRefundNeedsApproval() {
        FakePaymentService service = new FakePaymentService();
        CheckPaymentMethod check = new CheckPaymentMethod(service, "R01", CLOCK);
        Sale sale = endedSale();
        sale.setPayment(new CheckPayment(Money.ofCents(1000), sale.getDateTime(), "CHK9"));

        var outcome = check.refund("R01-000009", sale.getPayment(), Money.ofCents(1000), "C7");

        assertEquals(RefundState.NEEDS_APPROVAL, outcome.state());
        assertFalse(outcome.canBeSaved());
        assertTrue(service.requests.isEmpty());
    }

    /** A card method and a sale paid by it (authorization AUTH1, payment reference REF1); the refund is still to answer. */
    private CreditCardPaymentMethod cardWithPaidSale(FakePaymentService service, Sale[] paid) {
        service.answers.add(PaymentResult.approved("AUTH1", "REF1", "4242"));
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(() -> CardReadResult.ok(CARD), service,
                repoRecordingAuthorizations(new ArrayList<>()), "R01", CLOCK);
        paid[0] = endedSale();
        assertTrue(card.pay(paid[0], Money.ofCents(1000)).isApproved());
        return card;
    }

    // TC-UC2-47: card refund approved: the Payment Service gets the transaction ID of the return and the payment
    // reference of the sale (no card number); the state is CARD_REFUNDED with the reference; no status check
    @Test
    void cardRefundApproved() {
        FakePaymentService service = new FakePaymentService();
        Sale[] paid = new Sale[1];
        CreditCardPaymentMethod card = cardWithPaidSale(service, paid);
        service.refundAnswers.add(PaymentResult.approved("RFND1", "REF1", null));

        var outcome = card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");

        assertEquals(RefundState.CARD_REFUNDED, outcome.state());
        assertEquals("REF1", outcome.reference());
        assertTrue(outcome.canBeSaved());
        assertEquals(1, service.refunds.size());
        assertEquals("R01-000009", service.refunds.get(0).transactionID());
        assertEquals("REF1", service.refunds.get(0).paymentReference());
        assertEquals(Money.ofCents(400), service.refunds.get(0).amount());
        assertTrue(service.statusChecks.isEmpty());
    }

    // TC-UC2-48: 9b2a card refund declined (confirmed failure): NEEDS_APPROVAL with the reason, nothing can be saved
    @Test
    void cardRefundDeclined() {
        FakePaymentService service = new FakePaymentService();
        Sale[] paid = new Sale[1];
        CreditCardPaymentMethod card = cardWithPaidSale(service, paid);
        service.refundAnswers.add(PaymentResult.declined("card closed"));

        var outcome = card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");

        assertEquals(RefundState.NEEDS_APPROVAL, outcome.state());
        assertEquals("card closed", outcome.reason());
        assertFalse(outcome.canBeSaved());
        assertTrue(service.statusChecks.isEmpty());
    }

    // TC-UC2-49: 9b2b no answer: the status is asked once with the same transaction ID; only a confirmed result
    // counts: APPROVED, DECLINED; PROCESSING or no answer is PENDING (saved, nothing paid)
    @Test
    void cardRefundWithoutAnswer() {
        FakePaymentService service = new FakePaymentService();
        Sale[] paid = new Sale[1];
        CreditCardPaymentMethod card = cardWithPaidSale(service, paid);
        service.refundAnswers.add(PaymentResult.notAvailable("timeout"));
        service.statusAnswers.add(PaymentResult.processing());
        var pending = card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");
        assertEquals(RefundState.PENDING, pending.state());
        assertTrue(pending.canBeSaved());
        assertEquals(List.of("R01-000009"), service.statusChecks);

        service.refundAnswers.add(PaymentResult.notAvailable("timeout"));
        service.statusAnswers.add(PaymentResult.approved("RFND1", "REF1", null));
        var late = card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");
        assertEquals(RefundState.CARD_REFUNDED, late.state());
        assertEquals("REF1", late.reference());

        service.refundAnswers.add(PaymentResult.notAvailable("timeout"));
        service.statusAnswers.add(PaymentResult.declined("card closed"));
        assertEquals(RefundState.NEEDS_APPROVAL,
                card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7").state());

        service.refundAnswers.add(PaymentResult.notAvailable("timeout"));
        service.statusAnswers.add(PaymentResult.notAvailable("timeout"));
        assertEquals(RefundState.PENDING,
                card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7").state());
    }

    // TC-UC2-50: a retry of the same return uses the same transaction ID (the Payment Service never refunds twice,
    // IR-02); a payment that is not a card payment is refused
    @Test
    void cardRefundRetryUsesTheSameTransactionID() {
        FakePaymentService service = new FakePaymentService();
        Sale[] paid = new Sale[1];
        CreditCardPaymentMethod card = cardWithPaidSale(service, paid);
        service.refundAnswers.add(PaymentResult.notAvailable("timeout"));
        service.statusAnswers.add(PaymentResult.processing());
        service.refundAnswers.add(PaymentResult.approved("RFND1", "REF1", null));

        card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");
        card.refund("R01-000009", paid[0].getPayment(), Money.ofCents(400), "C7");

        assertEquals(2, service.refunds.size());
        assertEquals(service.refunds.get(0), service.refunds.get(1));
        Sale cashSale = endedSale();
        cashSale.setPayment(new CheckPayment(Money.ofCents(1000), cashSale.getDateTime(), "CHK9"));
        assertThrows(IllegalArgumentException.class,
                () -> card.refund("R01-000010", cashSale.getPayment(), Money.ofCents(400), "C7"));
    }

    // getAvailableTenders: the tenders of the configuration; a tender that is not enabled is refused (AD-08)
    @Test
    void tendersOfTheConfiguration() {
        CashPaymentMethod cash = new CashPaymentMethod((r, e) -> DrawerStatus.OPENED, () -> "C7", CLOCK);
        CreditCardPaymentMethod card = new CreditCardPaymentMethod(CardReadResult::error, new FakePaymentService(),
                repoRecordingAuthorizations(new ArrayList<>()), "R01", CLOCK);
        PaymentMethods methods = new PaymentMethods(List.of(cash, card), t -> t != TenderType.CREDIT_CARD);
        assertEquals(List.of(new TenderStatus(TenderType.CASH, true), new TenderStatus(TenderType.CREDIT_CARD, false)),
                methods.availableTenders());
        assertEquals(cash, methods.get(TenderType.CASH));
        assertThrows(IllegalArgumentException.class, () -> methods.get(TenderType.CHECK));
    }
}
