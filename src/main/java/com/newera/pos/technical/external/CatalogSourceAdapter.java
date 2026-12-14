package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.technical.logging.EventLog;

import java.nio.file.Path;
import java.time.Duration;

/**
 * CatalogSourceAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Reads the catalog export file of the back-office system (in our project through the stub of DC-01) with the
 * 10 s timeout of AD-07, and answers NOT_AVAILABLE when the file location does not answer in time or the file cannot
 * be read. The import runs in the background at start-up, so it never delays the login (IR-17, NFR-02).
 */
public class CatalogSourceAdapter implements CatalogSource {

    public static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final CatalogSource source;
    private final TimedCall timedCall;

    public CatalogSourceAdapter(CatalogSource source, EventLog eventLog) {
        this(source, eventLog, TIMEOUT);
    }

    public CatalogSourceAdapter(CatalogSource source, EventLog eventLog, Duration timeout) {
        this.source = source;
        this.timedCall = new TimedCall("Catalog Source", timeout, eventLog);
    }

    @Override
    public CatalogImport importCatalog(Path exportFile, CatalogFileInfo lastImported) {
        return timedCall.call(() -> source.importCatalog(exportFile, lastImported),
                () -> CatalogImport.notAvailable("catalog export file not reached"));
    }
}
