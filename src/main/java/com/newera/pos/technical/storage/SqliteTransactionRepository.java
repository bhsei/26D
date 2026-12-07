package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.PendingRefund;
import com.newera.pos.application.interfaces.TransactionRepository;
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
 * SqliteTransactionRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SqliteTransactionRepository implements TransactionRepository {

    @Override
    public String nextTransactionID() {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.nextTransactionID");
    }

    @Override
    public String nextCustomerID() {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.nextCustomerID");
    }

    @Override
    public void saveCompleted(Transaction t, AccountingRecord record) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.saveCompleted");
    }

    @Override
    public Optional<Transaction> find(String transactionID) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.find");
    }

    @Override
    public Optional<Customer> findCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.findCustomer");
    }

    @Override
    public Map<Integer, Integer> returnedQuantities(String receiptNumber) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.returnedQuantities");
    }

    @Override
    public List<Rental> findOpenRentalsOfCustomer(String customerID) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.findOpenRentalsOfCustomer");
    }

    @Override
    public Optional<Rental> findOpenRentalOfItem(String serialNumber) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.findOpenRentalOfItem");
    }

    @Override
    public void addRefundStatus(String refundID, RefundState state, String reference) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.addRefundStatus");
    }

    @Override
    public List<PendingRefund> findPendingRefunds(int limit, int offset) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.findPendingRefunds");
    }

    @Override
    public void saveOpenAuthorization(String transactionID, String paymentReference) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.saveOpenAuthorization");
    }

    @Override
    public void deleteOpenAuthorization(String transactionID) {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.deleteOpenAuthorization");
    }

    @Override
    public List<String> findOpenAuthorizations() {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.findOpenAuthorizations");
    }

    @Override
    public Optional<Receipt> lastReceipt() {
        throw new UnsupportedOperationException("TODO: SqliteTransactionRepository.lastReceipt");
    }
}
