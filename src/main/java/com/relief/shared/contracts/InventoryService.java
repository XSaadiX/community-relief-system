package com.relief.shared.contracts;

import com.relief.shared.model.InventoryItemSummary;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Contract for Module 2: Donations, Inventory & Aid Kits (Owned by Member 2).
 * Backed by Composite (InventoryComponent / SupplyItem / AidKit) and Builder (AidKitBuilder / AidKitDirector).
 *
 * Also a {@link LeafDemandResolver}: kits are virtual bundles whose stock is derived from leaf SupplyItems.
 */
public interface InventoryService extends LeafDemandResolver {
    /**
     * Records a donation batch. Adding stock to an existing item keeps the EARLIEST expiration date
     * (min(existing, new)) so shelf-life checks stay conservative. Throws ValidationException if
     * {@code itemId} belongs to an AidKit (kits are assembled, never donated) or if ID/name/quantity are invalid.
     */
    InventoryItemSummary recordDonation(String itemId, String name, String category,
                                        int quantity, LocalDate expirationDate, String warehouseBin);

    InventoryItemSummary assemblePresetKit(String kitId, String presetType);

    InventoryItemSummary assembleCustomKit(String kitId, String kitName, String category,
                                           Map<String, Integer> componentQuantities, int minShelfLifeDays);

    List<InventoryItemSummary> listAllInventory();

    /**
     * Returns a snapshot of available stock counts keyed by item or kit ID (used by Member 4's AllocationEngine).
     * NOTE: kit counts are derived from the SAME leaf stock as item counts — never treat them as independent.
     * Use {@link #resolveLeafDemand(String, int)} to check a plan against real leaf stock.
     */
    Map<String, Integer> getAvailableStockMap();

    /**
     * Atomically reserves stock (kits are flattened to total leaf demand first);
     * throws OverAllocationException with NO partial deduction if any leaf is insufficient.
     */
    void reserveStock(String itemOrKitId, int quantity);

    /**
     * Releases previously reserved stock. Used by Member 4's Memento rollback and by the Facade when a
     * delivery mission is cancelled (Member 5's CancelDispatchCommand must NOT release stock itself,
     * otherwise stock is released twice).
     */
    void releaseStock(String itemOrKitId, int quantity);

    /**
     * Renders a formatted tree representation of all items and nested AidKits (demonstrates Composite traversal).
     */
    String renderInventoryTree();
}
