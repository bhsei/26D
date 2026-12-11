package com.newera.pos.ui.api;

/**
 * An answer of the system API that is not 200: the HTTP status, the error code and the text for the cashier
 * (system_interfaces.md §2, "Errors"). The controllers throw it; {@link ApiErrors} turns it into
 * {@code {"error": "<code>", "message": "<text for the cashier>"}}.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    /** 400: invalid input, for example a quantity that is not a whole number. */
    public static ApiException invalid(String message) {
        return new ApiException(400, "INVALID_INPUT", message);
    }

    /** 403: store manager approval missing or wrong. */
    public static ApiException notApproved() {
        return new ApiException(403, "NOT_APPROVED", "Store manager approval needed");
    }

    /** 404: unknown item, sale, rental or customer. */
    public static ApiException notFound(String code, String message) {
        return new ApiException(404, code, message);
    }

    /** 409: not allowed in the current state. */
    public static ApiException conflict(String code, String message) {
        return new ApiException(409, code, message);
    }

    /** 422: against a business rule. */
    public static ApiException rule(String code, String message) {
        return new ApiException(422, code, message);
    }
}
