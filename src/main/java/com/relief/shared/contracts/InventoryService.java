package com.relief.shared.contracts;

import com.relief.shared.model.InventoryItemSummary;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Contract for Module 2: Donations, Inventory & Aid Kits (Owned by Member 2).
 * Backed by Composite (InventoryComponent / SupplyItem / AidKit) and Builder (AidKitBuilder / AidKitDirector).
 */
public interface InventoryService {
    InventoryItemSummary recordDonation(String itemId, String name, String category,
                                        int quantity, LocalDate expirationDate, String warehouseBin);

    InventoryItemSummary assemblePresetKit(String kitId, String presetType);

    InventoryItemSummary assembleCustomKit(String kitId, String kitName, String category,
                                           Map<String, Integer> componentQuantities, int minShelfLifeDays);

    List<InventoryItemSummary> listAllInventory();

    /**
     * Returns a snapshot of available stock counts keyed by item or kit ID (used by Member 4's AllocationEngine).
     */
    Map<String, Integer> getAvailableStockMap();

    /**
     * Atomically reserves stock; throws OverAllocationException if insufficient stock exists.
     */
    void reserveStock(String itemOrKitId, int quantity);

    /**
     * Releases previously reserved stock (used by Member 4's Memento rollback & Member 5's Cancel command).
     */
    void releaseStock(String itemOrKitId, int quantity);

    /**
     * Renders a formatted tree representation of all items and nested AidKits (demonstrates Composite traversal).
     */
    String renderInventoryTree();
}
