package com.newera.pos.ui.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.newera.pos.domain.shared.Money;
import io.javalin.http.Context;
import java.io.IOException;
import java.math.BigDecimal;

/**
 * The JSON of the system API (system_interfaces.md §2, "Format"): UTF-8, money as a string with two decimals
 * ({@code "37.90"}, never a floating-point number, DR-17), dates and times in ISO 8601, and no null fields.
 * The controllers read the body of a request with the helpers of this class: a missing or wrong field is a 400.
 */
public final class ApiJson {

    private static final ObjectMapper MAPPER = createMapper();

    private ApiJson() {
    }

    /** The mapper that Javalin uses for {@code ctx.json} (PosApplication). */
    public static ObjectMapper mapper() {
        return MAPPER;
    }

    private static ObjectMapper createMapper() {
        SimpleModule money = new SimpleModule("Money");
        money.addSerializer(Money.class, new JsonSerializer<>() {
            @Override
            public void serialize(Money value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value.toString());
            }
        });
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(money)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    /** The body of the request as JSON; an empty body is an empty object. */
    public static JsonNode body(Context ctx) {
        String text = ctx.body();
        if (text == null || text.isBlank()) {
            return MAPPER.createObjectNode();
        }
        try {
            return MAPPER.readTree(text);
        } catch (IOException e) {
            throw ApiException.invalid("The body is not valid JSON");
        }
    }

    /** A text field that must be there and not be empty. */
    public static String text(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.isValueNode() || value.asText().isBlank()) {
            throw ApiException.invalid("The field " + field + " is missing");
        }
        return value.asText().trim();
    }

    /** A text field that may be missing (null). */
    public static String optionalText(JsonNode body, String field) {
        JsonNode value = body.get(field);
        return value == null || value.isNull() || value.asText().isBlank() ? null : value.asText().trim();
    }

    /** A whole number (a quantity, a number of days); "2.5" or "two" is a 400. */
    public static int wholeNumber(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value == null || !value.canConvertToInt() || (value.isNumber() && !value.isIntegralNumber())) {
            if (value != null && value.isTextual() && value.asText().trim().matches("-?\\d{1,9}")) {
                return Integer.parseInt(value.asText().trim());
            }
            throw ApiException.invalid("The field " + field + " must be a whole number");
        }
        return value.asInt();
    }

    /** An amount of money: a string with at most two decimals, for example "37.90" (DR-17); a bare number is a 400. */
    public static Money money(JsonNode body, String field) {
        JsonNode value = body.get(field);
        if (value != null && value.isNumber()) {
            throw ApiException.invalid("The field " + field + " must be a string with two decimals, for example \"37.90\"");
        }
        return money(text(body, field), field);
    }

    /** Parses an amount of money; a negative amount is left to the handler (8a, 3a). */
    public static Money money(String text, String field) {
        try {
            BigDecimal amount = new BigDecimal(text.trim());
            if (amount.scale() > 2) {
                throw ApiException.invalid("The field " + field + " has more than two decimals");
            }
            return Money.ofCents(amount.movePointRight(2).longValueExact());
        } catch (NumberFormatException | ArithmeticException e) {
            throw ApiException.invalid("The field " + field + " is not an amount of money");
        }
    }

    /** The store manager of a request: {@code "manager": {"employeeID": "...", "pin": "..."}} (FR-06, FR-45). */
    public static Manager manager(JsonNode body) {
        JsonNode manager = body.get("manager");
        if (manager == null || !manager.isObject()) {
            throw ApiException.notApproved();
        }
        String employeeID = optionalText(manager, "employeeID");
        String pin = optionalText(manager, "pin");
        if (employeeID == null || pin == null) {
            throw ApiException.notApproved();
        }
        return new Manager(employeeID, pin);
    }

    /** The store manager and the PIN of one request; the PIN is never logged or returned (NFR-07). */
    public record Manager(String employeeID, String pin) {

        @Override
        public String toString() {
            return "Manager[" + employeeID + "]";
        }
    }
}
