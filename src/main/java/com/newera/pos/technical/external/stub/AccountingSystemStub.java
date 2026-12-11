package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.Acknowledgement;
import com.newera.pos.application.interfaces.AccountingSystem;
import com.newera.pos.domain.transactions.AccountingRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stub of the Accounting System (DC-01, IR-06, IR-07). The real Accounting System is out of the scope of the project.
 *
 * <p>Rules of the simulation, for the tests of the test plan (TC-UC4-102, TC-UC4-103) and the demo:
 * <ul>
 *   <li>A record is acknowledged RECEIVED with its transaction ID. The same transaction ID sent twice is accepted
 *       again and kept once, since the POS sends a record again when the acknowledgement is lost (IR-07).</li>
 *   <li>{@link #failNextSends(int)}: the next sends get no answer, then the stub answers again (a retry is needed).</li>
 *   <li>{@link #reject(String, String)}: that transaction is REJECTED with the reason, as a record with a field
 *       the Accounting System cannot read.</li>
 *   <li>{@code setDelay} and {@code setOffline} of {@link SimulatedSystem}: no answer at all.</li>
 * </ul>
 */
public class AccountingSystemStub extends SimulatedSystem implements AccountingSystem {

    private final Map<String, AccountingRecord> received = new LinkedHashMap<>();
    private final Map<String, String> rejections = new LinkedHashMap<>();
    private int sendsToFail;

    @Override
    public Acknowledgement send(AccountingRecord record) {
        simulateNetwork();
        synchronized (this) {
            if (sendsToFail > 0) {
                sendsToFail--;
                throw new IllegalStateException("no answer from the Accounting System");
            }
            String id = record.getTransactionID();
            String reason = rejections.get(id);
            if (reason != null) {
                return Acknowledgement.rejected(reason);
            }
            received.put(id, record);
            return Acknowledgement.received(id);
        }
    }

    /** The next {@code count} sends get no answer. */
    public synchronized void failNextSends(int count) {
        this.sendsToFail = count;
    }

    /** The records of this transaction are refused with this reason. */
    public synchronized void reject(String transactionID, String reason) {
        rejections.put(transactionID, reason);
    }

    /** Records received so far, once per transaction ID, in the order they first arrived. */
    public synchronized List<AccountingRecord> receivedRecords() {
        return new ArrayList<>(received.values());
    }
}
