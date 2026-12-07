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

    List<PendingRefund> findPendingRefunds(int limit, int offset);

    void saveOpenAuthorization(String transactionID, String paymentReference);

    void deleteOpenAuthorization(String transactionID);

    List<String> findOpenAuthorizations();

    Optional<Receipt> lastReceipt();
}
