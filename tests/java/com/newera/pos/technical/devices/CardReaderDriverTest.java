package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.CardReadResult;
import com.newera.pos.application.interfaces.CardToken;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class CardReaderDriverTest {

    private final CardReaderDriver reader = new CardReaderDriver();

    @Test
    void readsTheDemoCardByDefault() {
        assertEquals(CardReadResult.ok(CardReaderDriver.DEMO_CARD), reader.read());
    }

    @Test
    void readsTheCardThatWasPresented() {
        CardToken declined = new CardToken("DECLINE-0002", "0002", YearMonth.of(2028, 6));
        reader.presentCard(declined);

        assertEquals(declined, reader.read().card());
    }

    @Test
    void answersErrorWhenNoCardCanBeRead() {
        reader.presentNoCard();

        CardReadResult result = reader.read();

        assertEquals(CardReadResult.Status.ERROR, result.status());
        assertNull(result.card());
    }

    @Test
    void neverShowsTheTokenInText() {
        assertFalse(CardReaderDriver.DEMO_CARD.toString().contains("tok-demo"));
        assertFalse(reader.read().toString().contains("tok-demo"));
    }
}
