package com.newera.pos.technical.storage;

import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import com.newera.pos.domain.transactions.AccountingRecord;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AccountingPayload: the Accounting record as JSON, the text of the column {@code accounting_queue.payload} (AD-06).
 * A flat object: strings, whole numbers (money in cents), booleans and null.
 */
final class AccountingPayload {

    private AccountingPayload() {
    }

    static String toJson(AccountingRecord r) {
        StringBuilder sb = new StringBuilder("{");
        field(sb, "transactionID", r.getTransactionID());
        field(sb, "type", r.getType());
        field(sb, "dateTime", r.getDateTime() == null ? null : r.getDateTime().toString());
        sb.append(",\"subtotalCents\":").append(r.getSubtotal().cents());
        sb.append(",\"taxCents\":").append(r.getTax().cents());
        sb.append(",\"totalCents\":").append(r.getTotal().cents());
        sb.append(",\"taxToBeCorrected\":").append(r.isTaxToBeCorrected());
        field(sb, "tender", r.getTender() == null ? null : r.getTender().name());
        field(sb, "authorizationCode", r.getAuthorizationCode());
        return sb.append('}').toString();
    }

    private static void field(StringBuilder sb, String name, String value) {
        if (sb.length() > 1) {
            sb.append(',');
        }
        sb.append('"').append(name).append("\":");
        if (value == null) {
            sb.append("null");
            return;
        }
        sb.append('"');
        for (char ch : value.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append('"');
    }

    static AccountingRecord fromJson(String json) {
        Map<String, Object> m = parse(json);
        try {
            String tender = (String) m.get("tender");
            String dateTime = (String) m.get("dateTime");
            return new AccountingRecord((String) m.get("transactionID"), (String) m.get("type"),
                    dateTime == null ? null : Instant.parse(dateTime),
                    Money.ofCents((Long) m.get("subtotalCents")), Money.ofCents((Long) m.get("taxCents")),
                    Money.ofCents((Long) m.get("totalCents")), (Boolean) m.get("taxToBeCorrected"),
                    tender == null ? null : TenderType.valueOf(tender), (String) m.get("authorizationCode"));
        } catch (RuntimeException e) {
            throw new StorageException("The Accounting record in the queue cannot be read: " + json, e);
        }
    }

    private static Map<String, Object> parse(String json) {
        Map<String, Object> result = new LinkedHashMap<>();
        int[] pos = {0};
        skip(json, pos);
        expect(json, pos, '{');
        skip(json, pos);
        if (json.charAt(pos[0]) == '}') {
            return result;
        }
        while (true) {
            skip(json, pos);
            String key = string(json, pos);
            skip(json, pos);
            expect(json, pos, ':');
            skip(json, pos);
            result.put(key, value(json, pos));
            skip(json, pos);
            char next = json.charAt(pos[0]++);
            if (next == '}') {
                return result;
            }
            if (next != ',') {
                throw new StorageException("The Accounting record is not valid JSON: " + json);
            }
        }
    }

    private static Object value(String json, int[] pos) {
        char ch = json.charAt(pos[0]);
        if (ch == '"') {
            return string(json, pos);
        }
        if (json.startsWith("null", pos[0])) {
            pos[0] += 4;
            return null;
        }
        if (json.startsWith("true", pos[0])) {
            pos[0] += 4;
            return Boolean.TRUE;
        }
        if (json.startsWith("false", pos[0])) {
            pos[0] += 5;
            return Boolean.FALSE;
        }
        int start = pos[0];
        while (pos[0] < json.length() && "-0123456789".indexOf(json.charAt(pos[0])) >= 0) {
            pos[0]++;
        }
        return Long.parseLong(json.substring(start, pos[0]));
    }

    private static String string(String json, int[] pos) {
        expect(json, pos, '"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char ch = json.charAt(pos[0]++);
            if (ch == '"') {
                return sb.toString();
            }
            if (ch != '\\') {
                sb.append(ch);
                continue;
            }
            char esc = json.charAt(pos[0]++);
            switch (esc) {
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    sb.append((char) Integer.parseInt(json.substring(pos[0], pos[0] + 4), 16));
                    pos[0] += 4;
                }
                default -> sb.append(esc);
            }
        }
    }

    private static void skip(String json, int[] pos) {
        while (pos[0] < json.length() && Character.isWhitespace(json.charAt(pos[0]))) {
            pos[0]++;
        }
    }

    private static void expect(String json, int[] pos, char expected) {
        if (pos[0] >= json.length() || json.charAt(pos[0]++) != expected) {
            throw new StorageException("The Accounting record is not valid JSON: " + json);
        }
    }
}
