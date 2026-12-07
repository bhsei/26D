package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.domain.store.CashierSession;
import java.util.Optional;

/**
 * SqliteSessionRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class SqliteSessionRepository implements SessionRepository {

    @Override
    public void open(CashierSession s) {
        throw new UnsupportedOperationException("TODO: SqliteSessionRepository.open");
    }

    @Override
    public void close(CashierSession s) {
        throw new UnsupportedOperationException("TODO: SqliteSessionRepository.close");
    }

    @Override
    public Optional<CashierSession> findOpen() {
        throw new UnsupportedOperationException("TODO: SqliteSessionRepository.findOpen");
    }
}
