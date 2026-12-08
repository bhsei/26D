package com.newera.pos.technical.devices;

import com.newera.pos.application.interfaces.CardReadResult;
import com.newera.pos.application.interfaces.CardReader;
import com.newera.pos.application.interfaces.CardToken;

import java.time.YearMonth;

/**
 * CardReaderDriver: design class diagram, diagram 3 of 3 (assets/design_classes_technical.puml).
 * In our project the card reader is simulated (DC-01, AD-10): it reads the card that was presented, by default
 * the demo card {@link #DEMO_CARD} (approved by the Payment Service stub). A reader error is simulated with
 * {@link #presentNoCard()}.
 */
public class CardReaderDriver implements CardReader {

    public static final CardToken DEMO_CARD = new CardToken("tok-demo-4242", "4242", YearMonth.of(2029, 12));

    private volatile CardToken presented = DEMO_CARD;

    @Override
    public CardReadResult read() {
        CardToken card = presented;
        return card == null ? CardReadResult.error() : CardReadResult.ok(card);
    }

    /** The next reads give this card (for the tests and the demo, for example a card that is declined). */
    public void presentCard(CardToken card) {
        this.presented = card;
    }

    /** The next reads fail, as when the card cannot be read (UC1 ext. 9b1a). */
    public void presentNoCard() {
        this.presented = null;
    }
}
