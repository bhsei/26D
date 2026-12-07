package com.newera.pos.application.interfaces;

import com.newera.pos.domain.store.CashierSession;
import java.util.Optional;

/**
 * SessionRepository: design class diagram, diagram 3b of 3 (assets/design_classes_storage.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public interface SessionRepository {

    void open(CashierSession s);

    void close(CashierSession s);

    Optional<CashierSession> findOpen();
}
