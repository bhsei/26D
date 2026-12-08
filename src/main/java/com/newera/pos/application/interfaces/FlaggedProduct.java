package com.newera.pos.application.interfaces;

/**
 * FlaggedProduct: a product below its reorder threshold (FR-68, {@code listFlaggedProducts}). The stock level is the
 * estimate of the local copy until the next synchronisation.
 */
public record FlaggedProduct(String itemID, String name, int stockLevel, int reorderThreshold) {
}
