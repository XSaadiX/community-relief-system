package com.relief.inventory.composite;

import com.relief.shared.exceptions.ValidationException;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Composite Pattern (Structural, GoF p. 163)
 * Participant: Composite
 *
 * An AidKit holds children. A child is any InventoryComponent, so it can be a Leaf (SupplyItem)
 * or another Composite (AidKit). This is what lets a kit contain other kits.
 *
 * Every operation of the Component interface is done the same way:
 * the kit asks each of its children, then combines the answers.
 *
 * addComponent() is declared here in the Composite only, not in the Component interface,
 * so a Leaf can never be asked to add a child ("safe" Composite in GoF).
 */
public class AidKit implements InventoryComponent {
    private final String id;
    private final String name;
    private final String category;
    private final int minShelfLifeDays;
    private final int targetHouseholdSize;

    // children of this composite, and how many units of each child go into one kit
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

    /** GoF add(): adds a child. Adding the same child again increases its units per kit. */
    public void addComponent(InventoryComponent component, int unitsPerKit) {
        if (component == null) {
            throw new ValidationException("Kit component cannot be null.");
        }
        if (unitsPerKit <= 0) {
            throw new ValidationException("unitsPerKit must be positive.");
        }
        // a kit must not contain itself, directly or through one of its sub-kits
        if (component == this || containsComponent(component, this)) {
            throw new ValidationException("Circular kit reference detected when adding "
                    + component.getId() + " to " + id);
        }
        Integer current = components.get(component);
        if (current == null) {
            components.put(component, unitsPerKit);
        } else {
            components.put(component, current + unitsPerKit);
        }
    }

    public Map<InventoryComponent, Integer> getComponents() {
        return Collections.unmodifiableMap(components);
    }

    /** True if 'target' is somewhere inside 'start' (start itself is an AidKit or a leaf). */
    private static boolean containsComponent(InventoryComponent start, InventoryComponent target) {
        if (!start.isKit()) {
            return false;
        }
        AidKit kit = (AidKit) start;
        for (InventoryComponent child : kit.components.keySet()) {
            if (child == target || containsComponent(child, target)) {
                return true;
            }
        }
        return false;
    }

    // ---------------- Component operations ----------------

    @Override public String getId() { return id; }
    @Override public String getName() { return name; }
    @Override public String getCategory() { return category; }
    @Override public boolean isKit() { return true; }

    public int getMinShelfLifeDays() { return minShelfLifeDays; }
    public int getTargetHouseholdSize() { return targetHouseholdSize; }

    /**
     * Total leaf items needed for 'multiplier' kits. Each child is asked for its own leaf demand
     * (multiplied by its units per kit), and the answers are added together. A leaf that appears in
     * two branches (e.g. blankets in a sub-kit and directly in the bundle) is summed, never counted twice.
     */
    @Override
    public Map<SupplyItem, Integer> flattenLeafDemands(int multiplier) {
        Map<SupplyItem, Integer> totals = new LinkedHashMap<>();
        if (multiplier <= 0) {
            return totals;
        }
        for (Map.Entry<InventoryComponent, Integer> entry : components.entrySet()) {
            InventoryComponent child = entry.getKey();
            int unitsPerKit = entry.getValue();
            Map<SupplyItem, Integer> childDemands = child.flattenLeafDemands(unitsPerKit * multiplier);
            for (Map.Entry<SupplyItem, Integer> demand : childDemands.entrySet()) {
                SupplyItem leaf = demand.getKey();
                Integer soFar = totals.get(leaf);
                totals.put(leaf, (soFar == null ? 0 : soFar) + demand.getValue());
            }
        }
        return totals;
    }

    /**
     * How many complete kits can be built now: for every leaf, stock / units needed per kit,
     * and the smallest result wins (the limiting leaf).
     */
    @Override
    public int getAvailableQuantity() {
        Map<SupplyItem, Integer> leafDemands = flattenLeafDemands(1);
        if (leafDemands.isEmpty()) {
            return 0;
        }
        int buildable = Integer.MAX_VALUE;
        for (Map.Entry<SupplyItem, Integer> entry : leafDemands.entrySet()) {
            int possible = entry.getKey().getAvailableQuantity() / entry.getValue();
            if (possible < buildable) {
                buildable = possible;
            }
        }
        return buildable;
    }

    /** The earliest expiration date among all children (asked recursively). */
    @Override
    public LocalDate getEarliestExpirationDate() {
        LocalDate earliest = null;
        for (InventoryComponent child : components.keySet()) {
            LocalDate childDate = child.getEarliestExpirationDate();
            if (childDate != null && (earliest == null || childDate.isBefore(earliest))) {
                earliest = childDate;
            }
        }
        return earliest;
    }

    /** Draws this kit and then every child one level deeper, so nested kits appear inside their parent. */
    @Override
    public String describe(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append("  ".repeat(Math.max(0, indentLevel)))
          .append("+ [AidKit] ").append(name).append(" (").append(id).append(")")
          .append(" | Households: ").append(targetHouseholdSize)
          .append(" | Max Buildable Kits: ").append(getAvailableQuantity())
          .append(" | Earliest Exp: ").append(getEarliestExpirationDate());
        for (Map.Entry<InventoryComponent, Integer> entry : components.entrySet()) {
            String child = entry.getKey().describe(indentLevel + 1);
            int newline = child.indexOf('\n');
            int headerEnd = newline < 0 ? child.length() : newline;
            sb.append('\n').append(child, 0, headerEnd)
              .append(" [x").append(entry.getValue()).append(" per kit]")
              .append(child, headerEnd, child.length());
        }
        return sb.toString();
    }
}
