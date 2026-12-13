package com.relief.inventory.composite;

import com.relief.shared.exceptions.ValidationException;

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
    private final int targetHouseholdSize;
    private final Map<InventoryComponent, Integer> components = new LinkedHashMap<>();

    public AidKit(String id, String name, String category, int minShelfLifeDays) {
        this(id, name, category, minShelfLifeDays, 1);
    }

    public AidKit(String id, String name, String category, int minShelfLifeDays, int targetHouseholdSize) {
        if (targetHouseholdSize <= 0) {
            throw new ValidationException("targetHouseholdSize must be positive.");
        }
        this.id = id;
        this.name = name;
        this.category = category;
        this.minShelfLifeDays = minShelfLifeDays;
        this.targetHouseholdSize = targetHouseholdSize;
    }

    public void addComponent(InventoryComponent component, int unitsPerKit) {
        if (component == null) {
            throw new ValidationException("Kit component cannot be null.");
        }
        if (unitsPerKit <= 0) {
            throw new ValidationException("unitsPerKit must be positive.");
        }
        if (component == this || (component instanceof AidKit subKit && subKit.containsComponent(this))) {
            throw new ValidationException("Circular kit reference detected when adding " + component.getId() + " to " + id);
        }
        components.merge(component, unitsPerKit, Integer::sum);
    }

    private boolean containsComponent(InventoryComponent target) {
        for (InventoryComponent child : components.keySet()) {
            if (child == target) {
                return true;
            }
            if (child instanceof AidKit subKit && subKit.containsComponent(target)) {
                return true;
            }
        }
        return false;
    }

    public Map<InventoryComponent, Integer> getComponents() {
        return Collections.unmodifiableMap(components);
    }

    public int getMinShelfLifeDays() {
        return minShelfLifeDays;
    }

    public int getTargetHouseholdSize() {
        return targetHouseholdSize;
    }

    @Override public String getId() { return id; }
    @Override public String getName() { return name; }
    @Override public String getCategory() { return category; }
    @Override public boolean isKit() { return true; }

    @Override
    public Map<SupplyItem, Integer> flattenLeafDemands(int multiplier) {
        Map<SupplyItem, Integer> totals = new LinkedHashMap<>();
        if (multiplier <= 0) {
            return totals;
        }
        for (Map.Entry<InventoryComponent, Integer> entry : components.entrySet()) {
            Map<SupplyItem, Integer> childDemands = entry.getKey().flattenLeafDemands(entry.getValue() * multiplier);
            childDemands.forEach((leaf, qty) -> totals.merge(leaf, qty, Integer::sum));
        }
        return totals;
    }

    /**
     * Computes how many complete kits can currently be assembled from total flattened leaf demands.
     * Summing leaf demands across all branches ensures shared leaves in nested kits are not double-counted.
     */
    @Override
    public int getAvailableQuantity() {
        Map<SupplyItem, Integer> leafDemands = flattenLeafDemands(1);
        if (leafDemands.isEmpty()) {
            return 0;
        }
        return leafDemands.entrySet().stream()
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
          .append(" | Households: ").append(targetHouseholdSize)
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
