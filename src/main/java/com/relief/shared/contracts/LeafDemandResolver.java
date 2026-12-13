package com.relief.shared.contracts;

import java.util.Map;

/**
 * Flattens an item or (possibly nested) aid kit into the total number of leaf SupplyItem units it consumes.
 *
 * Why it exists: an AidKit's "available quantity" is virtual — it is computed from the same leaf stock that
 * individual item requests draw on. Allocation (Member 4) only sees IDs and counts, so without this resolver
 * a plan could promise both 45 x KIT-FOOD-FAM and 120 x ITM-RICE from the same rice, which then fails at commit.
 *
 * Implemented by Member 2's InventoryService and consumed by Member 4's DefaultAllocationService
 * (Context-level leaf feasibility guard) — keeps Allocation decoupled from the Composite classes.
 */
@FunctionalInterface
public interface LeafDemandResolver {
    /**
     * @return leaf item ID -> total units required to supply {@code quantity} of {@code itemOrKitId}.
     *         For a plain SupplyItem this is {@code {itemOrKitId: quantity}}. Shared leaves across nested
     *         sub-kits are summed. Unknown IDs resolve to {@code {itemOrKitId: quantity}} (which then has no stock).
     */
    Map<String, Integer> resolveLeafDemand(String itemOrKitId, int quantity);

    /** Identity resolver: treats every ID as a leaf (useful for unit tests that have no kits). */
    static LeafDemandResolver identity() {
        return (id, qty) -> Map.of(id, qty);
    }
}
