package com.relief.inventory.composite;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * GoF Pattern #3 — Composite (Structural, GoF p. 163)
 * Participant: Composite (supports nested AidKits as well as individual SupplyItems!)
 * Owned by Member 2.
 */
public class AidKit implements InventoryComponent {
    private final String id;
    private final String name;
    private final String category;
    private final int minShelfLifeDays;
    private final Map<InventoryComponent, Integer> components = new LinkedHashMap<>();

    public AidKit(String id, String name, String category, int minShelfLifeDays) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.minShelfLifeDays = minShelfLifeDays;
    }

    public void addComponent(InventoryComponent component, int unitsPerKit) {
        if (unitsPerKit <= 0) {
            throw new IllegalArgumentException("unitsPerKit must be positive");
        }
        components.put(component, unitsPerKit);
    }

    public Map<InventoryComponent, Integer> getComponents() {
        return Collections.unmodifiableMap(components);
    }

    public int getMinShelfLifeDays() {
        return minShelfLifeDays;
    }

    @Override public String getId() { return id; }
    @Override public String getName() { return name; }
    @Override public String getCategory() { return category; }
    @Override public boolean isKit() { return true; }

    /**
     * Computes how many complete kits can currently be assembled from child components.
     */
    @Override
    public int getAvailableQuantity() {
        if (components.isEmpty()) {
            return 0;
        }
        return components.entrySet().stream()
                .mapToInt(entry -> entry.getKey().getAvailableQuantity() / entry.getValue())
                .min()
                .orElse(0);
    }

    @Override
    public LocalDate getEarliestExpirationDate() {
        return components.keySet().stream()
                .map(InventoryComponent::getEarliestExpirationDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(null);
    }

    @Override
    public String describe(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append("  ".repeat(Math.max(0, indentLevel)))
          .append("+ [AidKit] ").append(name).append(" (").append(id).append(")")
          .append(" | Max Buildable Kits: ").append(getAvailableQuantity())
          .append(" | Earliest Exp: ").append(getEarliestExpirationDate());
        for (Map.Entry<InventoryComponent, Integer> entry : components.entrySet()) {
            sb.append("\n")
              .append(entry.getKey().describe(indentLevel + 1))
              .append(" [x").append(entry.getValue()).append(" per kit]");
        }
        return sb.toString();
    }
}
