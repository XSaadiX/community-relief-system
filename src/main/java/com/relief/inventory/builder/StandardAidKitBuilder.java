package com.relief.inventory.builder;

import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;
import com.relief.shared.exceptions.ValidationException;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builder Pattern (Creational, GoF p. 97)
 * Participant: ConcreteBuilder
 *
 * Remembers each part given to it, and only creates the AidKit (the Product) in build().
 * build() checks everything at once:
 *   1. the kit has an ID and a name
 *   2. the kit has at least one component
 *   3. no component is already expired
 *   4. every component lasts at least minShelfLifeDays from today
 * After build() the builder is reset (even if a check failed), so it can build the next kit from zero.
 */
public class StandardAidKitBuilder implements AidKitBuilder {
    private static final int DEFAULT_HOUSEHOLD_SIZE = 1;
    private static final String DEFAULT_CATEGORY = "GENERAL";

    // the parts collected so far
    private String id;
    private String name;
    private String category;
    private int minShelfLifeDays;
    private int targetHouseholdSize;
    private Map<InventoryComponent, Integer> components;

    public StandardAidKitBuilder() {
        reset();
    }

    @Override
    public AidKitBuilder withId(String id) {
        this.id = id;
        return this;
    }

    @Override
    public AidKitBuilder withName(String name) {
        this.name = name;
        return this;
    }

    @Override
    public AidKitBuilder withCategory(String category) {
        this.category = category;
        return this;
    }

    @Override
    public AidKitBuilder withMinShelfLifeDays(int days) {
        if (days < 0) {
            throw new ValidationException("Minimum shelf life cannot be negative.");
        }
        this.minShelfLifeDays = days;
        return this;
    }

    @Override
    public AidKitBuilder withTargetHouseholdSize(int householdSize) {
        if (householdSize <= 0) {
            throw new ValidationException("Target household size must be positive.");
        }
        this.targetHouseholdSize = householdSize;
        return this;
    }

    @Override
    public AidKitBuilder addComponent(InventoryComponent component, int quantityPerKit) {
        if (component == null) {
            throw new ValidationException("Kit component cannot be null.");
        }
        if (quantityPerKit <= 0) {
            throw new ValidationException("Quantity per kit must be positive for " + component.getId() + ".");
        }
        Integer current = components.get(component);
        if (current == null) {
            components.put(component, quantityPerKit);
        } else {
            components.put(component, current + quantityPerKit);
        }
        return this;
    }

    /** Returns the finished Product (GoF getResult()). */
    @Override
    public AidKit build() {
        try {
            validate();
            AidKit kit = new AidKit(id.trim(), name.trim(), category, minShelfLifeDays, targetHouseholdSize);
            for (Map.Entry<InventoryComponent, Integer> entry : components.entrySet()) {
                kit.addComponent(entry.getKey(), entry.getValue());
            }
            return kit;
        } finally {
            reset();
        }
    }

    private void validate() {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Kit ID is required.");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Kit name is required.");
        }
        if (components.isEmpty()) {
            throw new ValidationException("Kit " + id + " must contain at least one component.");
        }
        LocalDate requiredUntil = LocalDate.now().plusDays(minShelfLifeDays);
        for (InventoryComponent component : components.keySet()) {
            LocalDate expiry = component.getEarliestExpirationDate();
            if (expiry == null) {
                continue; // non-perishable item
            }
            if (component.isExpired()) {
                throw new ValidationException(component.getId() + " expired on " + expiry
                        + " and cannot be added to kit " + id + ".");
            }
            if (expiry.isBefore(requiredUntil)) {
                throw new ValidationException(component.getId() + " expires on " + expiry
                        + ", but kit " + id + " needs at least " + minShelfLifeDays
                        + " days of shelf life (until " + requiredUntil + ").");
            }
        }
    }

    /** Clears every part so the next kit starts empty. */
    @Override
    public void reset() {
        id = null;
        name = null;
        category = DEFAULT_CATEGORY;
        minShelfLifeDays = 0;
        targetHouseholdSize = DEFAULT_HOUSEHOLD_SIZE;
        components = new LinkedHashMap<>();
    }
}
