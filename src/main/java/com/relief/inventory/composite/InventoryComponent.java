package com.relief.inventory.composite;

import java.time.LocalDate;
import java.util.Map;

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

    /**
     * Flattens this component (and any nested AidKits) into total required leaf SupplyItem quantities
     * for {@code multiplier} units of this component, summing duplicate leaves across branches.
     */
    Map<SupplyItem, Integer> flattenLeafDemands(int multiplier);
}
