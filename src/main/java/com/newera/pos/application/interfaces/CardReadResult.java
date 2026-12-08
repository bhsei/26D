package com.newera.pos.application.interfaces;

/**
 * CardReadResult: answer of the card reader (system_interfaces.md §4.2, IR-12): OK with the {@link CardToken},
 * or ERROR (reader error or no card read), after which {@code makePayment} answers CARD_NOT_READ and the
 * Payment Service is not called (UC1 ext. 9b1a).
 */
public record CardReadResult(Status status, CardToken card) {

    public enum Status { OK, ERROR }

    public static CardReadResult ok(CardToken card) {
        return new CardReadResult(Status.OK, card);
    }

    public static CardReadResult error() {
        return new CardReadResult(Status.ERROR, null);
    }

    public boolean isOk() {
        return status == Status.OK;
    }
}
