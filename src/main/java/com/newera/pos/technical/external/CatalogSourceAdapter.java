package com.newera.pos.technical.external;

import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import java.nio.file.Path;

/**
 * CatalogSourceAdapter: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * Generated skeleton (W13): the members are those of the diagram; the bodies are still to be written.
 */
public class CatalogSourceAdapter implements CatalogSource {

    @Override
    public CatalogImport importCatalog(Path exportFile, CatalogFileInfo lastImported) {
        throw new UnsupportedOperationException("TODO: CatalogSourceAdapter.importCatalog");
    }
}
