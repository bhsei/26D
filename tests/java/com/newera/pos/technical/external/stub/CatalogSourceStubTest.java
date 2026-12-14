package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogSourceStubTest {

    private static final Instant EXPORTED_AT = Instant.parse("2026-12-11T06:00:00Z");

    private final CatalogSourceStub stub = new CatalogSourceStub();

    @TempDir
    Path folder;

    private static Path exportFile() throws URISyntaxException {
        return Path.of(CatalogSourceStubTest.class.getResource("/catalog/catalog-export.json").toURI());
    }

    private Path write(String json) throws IOException {
        return Files.writeString(folder.resolve("catalog-export.json"), json);
    }

    @Test
    void readsTheProductsAndItemsOfAValidFile() throws Exception {
        CatalogImport result = stub.importCatalog(exportFile(), null);

        assertEquals(CatalogImport.Status.VALID, result.status());
        assertEquals(new CatalogFileInfo("catalog-export.json", EXPORTED_AT), result.file());
        List<ProductDescription> products = result.catalog().products();
        assertEquals(List.of("P-1001", "P-1002", "P-2001"), products.stream().map(ProductDescription::getItemID).toList());
        ProductDescription kayak = products.get(2);
        assertEquals(Money.ofCents(45000), kayak.getPrice());
        assertEquals(Money.ofCents(2500), kayak.rentalData().feePerDay());
        assertEquals(Money.ofCents(10000), kayak.rentalData().deposit());
        // #74: the file has no stock
        assertEquals(0, kayak.getStockLevel());

        List<Item> items = result.catalog().items();
        assertEquals(List.of(ItemStatus.AVAILABLE, ItemStatus.UNDER_MAINTENANCE), items.stream().map(Item::status).toList());
        assertEquals(kayak, items.get(0).description());
    }

    @Test
    void theFileAlreadyImportedIsNotImportedAgain() throws Exception {
        CatalogImport same = stub.importCatalog(exportFile(), new CatalogFileInfo("catalog-export.json", EXPORTED_AT));
        CatalogImport newer = stub.importCatalog(exportFile(),
                new CatalogFileInfo("catalog-export.json", Instant.parse("2026-12-10T06:00:00Z")));

        assertEquals(CatalogImport.noNewFile(), same);
        assertEquals(CatalogImport.Status.VALID, newer.status());
    }

    @Test
    void rejectsTheFileWithEveryProblemFound() throws Exception {
        Path file = write("""
                { "exportedAt": "2026-12-11T06:00:00Z",
                  "products": [
                    { "itemId": "P-1001", "name": "Tent", "reorderThreshold": 2, "rentable": false },
                    { "itemId": "P-1002", "name": "Stove", "price": "-1.00", "reorderThreshold": 3, "rentable": false },
                    { "itemId": "P-1002", "name": "Stove", "price": "34.50", "reorderThreshold": 3, "rentable": false },
                    { "itemId": "P-2001", "name": "Kayak", "price": "450.00", "reorderThreshold": 0, "rentable": true,
                      "rentalFeePerDay": "25.00" }
                  ],
                  "items": [
                    { "serialNumber": "KY-0001", "itemId": "P-1002", "status": "AVAILABLE" },
                    { "serialNumber": "KY-0002", "itemId": "P-2001", "status": "RENTED" }
                  ] }
                """);

        CatalogImport result = stub.importCatalog(file, null);

        assertEquals(CatalogImport.Status.REJECTED, result.status());
        List.of("products[0]: price missing",
                "products[1]: price -1.00 is not a valid amount",
                "products[2]: itemId P-1002 twice",
                "products[3]: deposit missing",
                "items[0]: itemId P-1002 is not a rentable product of the file",
                "items[1]: status RENTED is not AVAILABLE or UNDER_MAINTENANCE")
                .forEach(problem -> assertTrue(result.reason().contains(problem), problem + " in " + result.reason()));
        // the kayak is rentable in the file: only its missing deposit is reported, not its item
        assertFalse(result.reason().contains("items[1]: itemId"), result.reason());
    }

    @Test
    void rejectsAFileThatIsNotJson() throws Exception {
        CatalogImport result = stub.importCatalog(write("itemId;name;price\nP-1001;Tent;89.99"), null);

        assertEquals(CatalogImport.rejected("the file is not valid JSON"), result);
    }
}
