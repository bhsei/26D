package com.newera.pos.technical.external.stub;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.newera.pos.application.interfaces.Catalog;
import com.newera.pos.application.interfaces.CatalogFileInfo;
import com.newera.pos.application.interfaces.CatalogImport;
import com.newera.pos.application.interfaces.CatalogSource;
import com.newera.pos.domain.catalog.Item;
import com.newera.pos.domain.catalog.ItemStatus;
import com.newera.pos.domain.catalog.ProductDescription;
import com.newera.pos.domain.shared.Money;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stub of the Catalog Source (DC-01, IR-17): the folder where the back-office system puts its catalog export file.
 * The file is one JSON document (format agreed in issue #74):
 * <pre>
 * { "exportedAt": "2026-12-11T06:00:00Z",
 *   "products": [ { "itemId", "name", "price", "reorderThreshold", "rentable", "rentalFeePerDay", "deposit" } ],
 *   "items":    [ { "serialNumber", "itemId", "status" } ] }
 * </pre>
 *
 * <ul>
 *   <li>NO_NEW_FILE when no file is set, or the name and {@code exportedAt} are those of {@code lastImported}.</li>
 *   <li>REJECTED with every problem found, not only the first one; the previous catalog is kept.</li>
 *   <li>The file has no stock: every product is given stock 0, and {@code writeCatalog} keeps the stock of a product
 *       that is already in the store database (#74). An item can be AVAILABLE or UNDER_MAINTENANCE; the store
 *       database keeps RENTED for an item that is rented out.</li>
 *   <li>A file that cannot be read (missing, locked) is an error, which the adapter answers as NOT_AVAILABLE.</li>
 *   <li>{@code setDelay} and {@code setOffline} of {@link SimulatedSystem}: the folder is slow or not reached.</li>
 * </ul>
 */
public class CatalogSourceStub extends SimulatedSystem implements CatalogSource {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public CatalogImport importCatalog(Path exportFile, CatalogFileInfo lastImported) {
        simulateNetwork();
        if (exportFile == null) {
            return CatalogImport.noNewFile();
        }
        JsonNode root;
        try {
            root = JSON.readTree(Files.readString(exportFile));
        } catch (JsonProcessingException e) {
            return CatalogImport.rejected("the file is not valid JSON");
        } catch (NoSuchFileException e) {
            throw new IllegalStateException("catalog export file not found: " + exportFile.getFileName(), e);
        } catch (IOException e) {
            throw new IllegalStateException("catalog export file not readable: " + exportFile.getFileName(), e);
        }
        if (root == null || !root.isObject()) {
            return CatalogImport.rejected("the file is not a catalog export");
        }

        List<String> problems = new ArrayList<>();
        Instant exportedAt = instant(root, "exportedAt", problems);
        CatalogFileInfo file = new CatalogFileInfo(exportFile.getFileName().toString(), exportedAt);
        if (exportedAt != null && file.equals(lastImported)) {
            return CatalogImport.noNewFile();
        }

        Map<String, Boolean> rentableIDs = new LinkedHashMap<>();
        Map<String, ProductDescription> products = readProducts(root, rentableIDs, problems);
        List<Item> items = readItems(root, rentableIDs, products, problems);
        if (!problems.isEmpty()) {
            return CatalogImport.rejected(String.join("; ", problems));
        }
        return CatalogImport.valid(new Catalog(List.copyOf(products.values()), items), file);
    }

    /**
     * The valid products by item ID. {@code rentableIDs} gets every item ID of the file, also of a product with a
     * problem, so a second product with the same ID and the items of that product are reported correctly.
     */
    private static Map<String, ProductDescription> readProducts(JsonNode root, Map<String, Boolean> rentableIDs,
                                                                List<String> problems) {
        Map<String, ProductDescription> products = new LinkedHashMap<>();
        JsonNode list = root.get("products");
        if (list == null || !list.isArray()) {
            problems.add("products: missing");
            return products;
        }
        for (int i = 0; i < list.size(); i++) {
            JsonNode p = list.get(i);
            String where = "products[" + i + "]";
            String itemID = text(p, "itemId", where, problems);
            String name = text(p, "name", where, problems);
            Money price = money(p, "price", where, problems);
            Integer threshold = count(p, "reorderThreshold", where, problems);
            Boolean rentable = flag(p, "rentable", where, problems);
            Money fee = null;
            Money deposit = null;
            if (Boolean.TRUE.equals(rentable)) {
                fee = money(p, "rentalFeePerDay", where, problems);
                deposit = money(p, "deposit", where, problems);
            }
            if (itemID != null && rentableIDs.containsKey(itemID)) {
                problems.add(where + ": itemId " + itemID + " twice");
                continue;
            }
            if (itemID != null) {
                rentableIDs.put(itemID, Boolean.TRUE.equals(rentable));
            }
            if (itemID != null && name != null && price != null && threshold != null && rentable != null
                    && (!rentable || (fee != null && deposit != null))) {
                products.put(itemID, new ProductDescription(itemID, name, price, 0, threshold, rentable, fee, deposit));
            }
        }
        return products;
    }

    private static List<Item> readItems(JsonNode root, Map<String, Boolean> rentableIDs,
                                        Map<String, ProductDescription> products, List<String> problems) {
        List<Item> items = new ArrayList<>();
        JsonNode list = root.get("items");
        if (list == null || !list.isArray()) {
            problems.add("items: missing");
            return items;
        }
        Set<String> serialNumbers = new HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            JsonNode it = list.get(i);
            String where = "items[" + i + "]";
            String serialNumber = text(it, "serialNumber", where, problems);
            String itemID = text(it, "itemId", where, problems);
            String statusText = text(it, "status", where, problems);

            ProductDescription product = itemID == null ? null : products.get(itemID);
            if (itemID != null && !Boolean.TRUE.equals(rentableIDs.get(itemID))) {
                problems.add(where + ": itemId " + itemID + " is not a rentable product of the file");
            }
            ItemStatus status = null;
            if ("AVAILABLE".equals(statusText) || "UNDER_MAINTENANCE".equals(statusText)) {
                status = ItemStatus.valueOf(statusText);
            } else if (statusText != null) {
                problems.add(where + ": status " + statusText + " is not AVAILABLE or UNDER_MAINTENANCE");
            }
            if (serialNumber != null && !serialNumbers.add(serialNumber)) {
                problems.add(where + ": serialNumber " + serialNumber + " twice");
            } else if (serialNumber != null && product != null && product.isRentable() && status != null) {
                items.add(new Item(serialNumber, status, product));
            }
        }
        return items;
    }

    private static String text(JsonNode node, String field, String where, List<String> problems) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            problems.add(where + ": " + field + " missing");
            return null;
        }
        return value.asText().trim();
    }

    /** An amount as in the system API: a string with at most two decimals, not negative ("89.99"). */
    private static Money money(JsonNode node, String field, String where, List<String> problems) {
        String text = text(node, field, where, problems);
        if (text == null) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(text);
            if (amount.scale() <= 2 && amount.signum() >= 0) {
                return Money.ofCents(amount.movePointRight(2).longValueExact());
            }
        } catch (NumberFormatException | ArithmeticException e) {
            // reported below
        }
        problems.add(where + ": " + field + " " + text + " is not a valid amount");
        return null;
    }

    private static Integer count(JsonNode node, String field, String where, List<String> problems) {
        JsonNode value = node.get(field);
        if (value == null || !value.isInt() || value.asInt() < 0) {
            problems.add(where + ": " + field + " missing or not a whole number");
            return null;
        }
        return value.asInt();
    }

    private static Boolean flag(JsonNode node, String field, String where, List<String> problems) {
        JsonNode value = node.get(field);
        if (value == null || !value.isBoolean()) {
            problems.add(where + ": " + field + " missing or not true or false");
            return null;
        }
        return value.asBoolean();
    }

    private static Instant instant(JsonNode node, String field, List<String> problems) {
        JsonNode value = node.get(field);
        try {
            if (value != null && value.isTextual()) {
                return Instant.parse(value.asText());
            }
        } catch (DateTimeParseException e) {
            // reported below
        }
        problems.add(field + ": missing or not a date and time (2026-12-11T06:00:00Z)");
        return null;
    }
}
