package com.relief.inventory.builder;

import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;

/**
 * GoF Pattern #4 — Builder (Creational, GoF p. 97)
 * Participant: Builder
 * Owned by Member 2.
 *
 * TODO(Member-2): Implement StandardAidKitBuilder (ConcreteBuilder) and AidKitDirector (Director)
 * with preset kit recipes (Family Food Kit, Emergency Hygiene Kit, Winter Shelter Bundle, Full Household Bundle).
 */
public interface AidKitBuilder {
    AidKitBuilder withId(String id);
    AidKitBuilder withName(String name);
    AidKitBuilder withCategory(String category);
    AidKitBuilder withMinShelfLifeDays(int days);
    AidKitBuilder withTargetHouseholdSize(int householdSize);
    AidKitBuilder addComponent(InventoryComponent component, int quantityPerKit);
    AidKit build();
}
