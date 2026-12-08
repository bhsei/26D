package com.newera.pos.application;

import com.newera.pos.domain.payments.TenderType;

/**
 * TenderStatus: one tender of the configuration and whether it can be used now (getAvailableTenders, AD-08).
 * A card shown as not available can still be retried by the cashier (system_interfaces.md §3.2).
 */
public record TenderStatus(TenderType tender, boolean available) { }
