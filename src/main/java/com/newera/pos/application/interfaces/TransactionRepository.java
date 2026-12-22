package com.newera.pos.application.interfaces;

import com.newera.pos.domain.payments.RefundState;
import com.newera.pos.domain.transactions.AccountingRecord;
import com.newera.pos.domain.transactions.Customer;
import com.newera.pos.domain.transactions.Receipt;
import com.newera.pos.domain.transactions.Rental;
import com.newera.pos.domain.transactions.Transaction;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * TransactionRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface TransactionRepository {

    String nextTransactionID();

    String nextCustomerID();

    void saveCompleted(Transaction t, AccountingRecord record);

    Optional<Transaction> find(String transactionID);

    Optional<Customer> findCustomer(String customerID);

    Map<Integer, Integer> returnedQuantities(String receiptNumber);

    List<Rental> findOpenRentalsOfCustomer(String customerID);

    Optional<Rental> findOpenRentalOfItem(String serialNumber);

    void addRefundStatus(String refundID, RefundState state, String reference);

    /** Contract 9: the CASH_PAID row of a saved refund records the store manager and the reason of the approval. */
    void addRefundStatus(String refundID, RefundState state, String reference, String approvedBy, String approvalReason);

    /** The refund of a saved return or rental return with its current state, or empty when it has none. */
    Optional<RefundRecord> findRefund(String transactionID);

    /** The refunds whose current state is PENDING, oldest first (FR-77). */
    default List<PendingRefund> findPendingRefunds(int limit, int offset) {
        return findRefundsInState(RefundState.PENDING, limit, offset);
    }

    /**
     * The returns and rental returns of this register whose card refund is in the given current state, oldest first:
     * PENDING (not known yet) or NEEDS_APPROVAL (refused, a store manager can pay it in cash). FR-77, FR-26, FR-55.
     */
    List<PendingRefund> findRefundsInState(RefundState state, int limit, int offset);

    void saveOpenAuthorization(String transactionID, String paymentReference);

    void deleteOpenAuthorization(String transactionID);

    List<String> findOpenAuthorizations();

    /** The receipt of a saved transaction of any type, to print it again (FR-17, FR-29, FR-59). */
    Optional<Receipt> findReceipt(String receiptNumber);

    Optional<Receipt> lastReceipt();
}
