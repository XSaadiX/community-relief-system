package com.relief.inventory.builder;

import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;

/**
 * Builder Pattern (Creational, GoF p. 97)
 * Participant: Builder
 *
 * Declares the steps for building the Product (an AidKit) one part at a time.
 *   - the with...() and addComponent() methods are the "buildPart" steps
 *   - build() returns the finished Product (GoF calls this getResult())
 *
 * ConcreteBuilder: StandardAidKitBuilder.  Director: AidKitDirector.  Product: AidKit.
 */
public interface AidKitBuilder {
    /** Discards any parts left from an abandoned recipe. */
    void reset();

    AidKitBuilder withId(String id);
    AidKitBuilder withName(String name);
    AidKitBuilder withCategory(String category);
    AidKitBuilder withMinShelfLifeDays(int days);
    AidKitBuilder withTargetHouseholdSize(int householdSize);
    AidKitBuilder addComponent(InventoryComponent component, int quantityPerKit);
    AidKit build();
}
