package com.relief.inventory.composite;

import com.relief.shared.exceptions.OverAllocationException;

import java.time.LocalDate;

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
    private final LocalDate expirationDate;
    private final String warehouseBin;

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

    public void reserve(int amount) {
        if (amount > quantity) {
            throw new OverAllocationException("Insufficient stock for " + name + " (requested " + amount + ", available " + quantity + ")");
        }
        this.quantity -= amount;
    }

    public void release(int amount) {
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
    public String describe(int indentLevel) {
        return "  ".repeat(Math.max(0, indentLevel))
                + "- [Item] " + name + " (" + id + ") | Qty: " + quantity
                + " | Exp: " + expirationDate + " | Bin: " + warehouseBin;
    }
}
