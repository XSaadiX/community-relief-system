package com.relief.inventory.composite;

import java.time.LocalDate;
import java.util.Map;

/**
 * Composite Pattern (Structural, GoF p. 163)
 * Participant: Component
 *
 * The common interface for both the Leaf (SupplyItem) and the Composite (AidKit).
 * The client (the inventory service and the GUI) only talks to this interface,
 * so it treats a single item and a whole kit of kits in exactly the same way.
 */
public interface InventoryComponent {
    String getId();
    String getName();
    String getCategory();
    boolean isKit();

    /** Leaf: units in stock. Composite: how many complete kits can be built from current stock. */
    int getAvailableQuantity();

    /** Leaf: its own date. Composite: the earliest date of all its children. */
    LocalDate getEarliestExpirationDate();

    /** Text line(s) for the inventory tree; a Composite also draws its children. */
    String describe(int indentLevel);

    /**
     * Total leaf SupplyItem units needed for {@code multiplier} units of this component.
     * Leaf: {this: multiplier}. Composite: the sum of its children's demands.
     */
    Map<SupplyItem, Integer> flattenLeafDemands(int multiplier);

    /** True if the earliest expiration date is already in the past (for a kit: any expired part). */
    default boolean isExpired() {
        LocalDate earliest = getEarliestExpirationDate();
        return earliest != null && earliest.isBefore(LocalDate.now());
    }

    /**
     * True if the component expires within {@code days} days from today (an already expired component counts too).
     * Used by Tab 2 to highlight items and by Member 6's inventory report.
     */
    default boolean expiresWithinDays(int days) {
        LocalDate earliest = getEarliestExpirationDate();
        return earliest != null && !earliest.isAfter(LocalDate.now().plusDays(days));
    }
}
