package com.relief.inventory.composite;

import java.time.LocalDate;

/**
 * GoF Pattern #3 — Composite (Structural, GoF p. 163)
 * Participant: Component
 * Owned by Member 2.
 */
public interface InventoryComponent {
    String getId();
    String getName();
    String getCategory();
    boolean isKit();
    int getAvailableQuantity();
    LocalDate getEarliestExpirationDate();
    String describe(int indentLevel);
}
