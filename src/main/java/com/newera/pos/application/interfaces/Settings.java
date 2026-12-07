package com.newera.pos.application.interfaces;

import java.math.BigDecimal;

/**
 * Settings of the store (data model, table settings), as far as the use cases need them today:
 * the default tax rate used when the Tax Calculator is not available (IR-05).
 * TODO (UC4 and others): the other settings, such as the catalog import file.
 */
public record Settings(BigDecimal defaultTaxRate) {
}
