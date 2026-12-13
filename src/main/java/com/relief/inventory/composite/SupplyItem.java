package com.relief.inventory.composite;

import com.relief.shared.exceptions.OverAllocationException;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GoF Pattern #3 — Composite (Structural, GoF p. 163)
 * Participant: Leaf
 * Owned by Member 2.
 */
public class SupplyItem implements InventoryComponent {
    private final String id;
    private final String name;
    private final String category;
    private int quantity;
    private LocalDate expirationDate;
    private String warehouseBin;

    public SupplyItem(String id, String name, String category, int quantity,
                      LocalDate expirationDate, String warehouseBin) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.quantity = quantity;
        this.expirationDate = expirationDate;
        this.warehouseBin = warehouseBin;
    }

    public void addQuantity(int delta) {
        this.quantity += delta;
    }

    /**
     * Merges a newly donated batch into this item. Stock is pooled (no per-batch tracking in this prototype),
     * so the item conservatively keeps the EARLIEST expiration date of any batch it contains:
     * a batch expiring in 5 days makes the whole item "expires in 5 days".
     * If a non-blank warehouseBin is supplied, it updates the recorded bin location.
     */
    public void mergeBatch(int addedQuantity, LocalDate batchExpirationDate, String newWarehouseBin) {
        addQuantity(addedQuantity);
        if (batchExpirationDate != null
                && (expirationDate == null || batchExpirationDate.isBefore(expirationDate))) {
            this.expirationDate = batchExpirationDate;
        }
        if (newWarehouseBin != null && !newWarehouseBin.isBlank()) {
            this.warehouseBin = newWarehouseBin;
        }
    }

    public void reserve(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Reserve amount cannot be negative.");
        }
        if (amount > quantity) {
            throw new OverAllocationException("Insufficient stock for " + name + " (requested " + amount + ", available " + quantity + ")");
        }
        this.quantity -= amount;
    }

    public void release(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Release amount cannot be negative.");
        }
        this.quantity += amount;
    }

    public String getWarehouseBin() { return warehouseBin; }

    @Override public String getId() { return id; }
    @Override public String getName() { return name; }
    @Override public String getCategory() { return category; }
    @Override public boolean isKit() { return false; }
    @Override public int getAvailableQuantity() { return quantity; }
    @Override public LocalDate getEarliestExpirationDate() { return expirationDate; }

    @Override
    public Map<SupplyItem, Integer> flattenLeafDemands(int multiplier) {
        Map<SupplyItem, Integer> map = new LinkedHashMap<>();
        if (multiplier > 0) {
            map.put(this, multiplier);
        }
        return map;
    }

    @Override
    public String describe(int indentLevel) {
        return "  ".repeat(Math.max(0, indentLevel))
                + "- [Item] " + name + " (" + id + ") | Qty: " + quantity
                + " | Exp: " + expirationDate + " | Bin: " + warehouseBin;
    }
}
