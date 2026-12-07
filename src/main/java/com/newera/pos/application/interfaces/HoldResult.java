package com.newera.pos.application.interfaces;

/**
 * Answer of StoreDatabaseSync.putHold (UC3 step 7): the item is held for this rental, held by another register,
 * or the store database is not available (the rental goes on from the local copy; a conflict is found later, AD-05).
 */
public enum HoldResult {
    HELD,
    HELD_BY_OTHER,
    NOT_AVAILABLE
}
