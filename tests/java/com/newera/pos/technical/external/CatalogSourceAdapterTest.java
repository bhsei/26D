package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.technical.external.stub.CatalogSourceStub;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CatalogSourceAdapterTest {

    private final CatalogSourceStub stub = new CatalogSourceStub();
    private final RecordingEventLog log = new RecordingEventLog();
    private final CatalogSourceAdapter adapter = new CatalogSourceAdapter(stub, log, Duration.ofMillis(200));

    @TempDir
    Path folder;

    @Test
    void answersNotAvailableAfterTheTimeout() {
        stub.setDelay(Duration.ofSeconds(2));

        assertEquals(CatalogImport.Status.NOT_AVAILABLE, adapter.importCatalog(folder.resolve("catalog.json"), null).status());
        assertEquals(List.of("Catalog Source: timeout after 200 ms"), log.failedAttempts);
    }

    @Test
    void aMissingFileIsNotAvailable() {
        CatalogImport result = adapter.importCatalog(folder.resolve("catalog.json"), null);

        assertEquals(CatalogImport.Status.NOT_AVAILABLE, result.status());
        assertEquals(1, log.failedAttempts.size());
    }
}
