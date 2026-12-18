package com.relief.inventory.builder;

import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;
import com.relief.shared.exceptions.ValidationException;

import java.util.Map;

/**
 * Builder Pattern (Creational, GoF p. 97)
 * Participant: Director
 *
 * Knows the order of steps for each standard kit (the recipe) and calls those steps on a Builder.
 * The Director never creates an AidKit with "new" itself; the Builder does that in build().
 *
 * construct(presetType, kitId) is the GoF construct() operation: it picks the right recipe.
 *
 * The catalog is the inventory's map of all items and kits. If the nested household bundle needs a
 * sub-kit that is not in the catalog yet, the Director builds that sub-kit first and adds it to the catalog.
 */
public class AidKitDirector {
    public static final String FAMILY_FOOD_KIT_ID = "KIT-FOOD-FAM";
    public static final String EMERGENCY_HYGIENE_KIT_ID = "KIT-HYGIENE-EMG";

    private final Map<String, InventoryComponent> catalog;
    private final AidKitBuilder builder;

    public AidKitDirector(Map<String, InventoryComponent> catalog, AidKitBuilder builder) {
        if (catalog == null || builder == null) {
            throw new IllegalArgumentException("catalog and builder are required");
        }
        this.catalog = catalog;
        this.builder = builder;
    }

    /** GoF construct(): builds one of the four preset kits using this Director's builder. */
    public AidKit construct(String presetType, String kitId) {
        if (presetType == null || presetType.isBlank()) {
            throw new ValidationException("Preset kit type is required.");
        }
        switch (presetType.trim().toUpperCase()) {
            case "FAMILY_FOOD":
                return buildFamilyFoodKit(builder, kitId);
            case "EMERGENCY_HYGIENE":
                return buildEmergencyHygieneKit(builder, kitId);
            case "WINTER_SHELTER":
                return buildWinterShelterKit(builder, kitId);
            case "FULL_HOUSEHOLD_BUNDLE":
                return buildFullHouseholdBundle(builder, kitId);
            default:
                throw new ValidationException("Unknown preset kit type: " + presetType);
        }
    }

    /** Recipe: 2 Rice + 2 Beans + 2 Water, at least 90 days shelf life, for a household of 4. */
    public AidKit buildFamilyFoodKit(AidKitBuilder builder, String kitId) {
        builder.reset();
        builder.withId(kitId);
        builder.withName("Family Food Aid Kit");
        builder.withCategory("FOOD");
        builder.withMinShelfLifeDays(90);
        builder.withTargetHouseholdSize(4);
        builder.addComponent(findComponent("ITM-RICE"), 2);
        builder.addComponent(findComponent("ITM-BEANS"), 2);
        builder.addComponent(findComponent("ITM-WATER"), 2);
        return builder.build();
    }

    /** Recipe: 2 Soap + 1 First-Aid Pouch, at least 180 days shelf life, for a household of 4. */
    public AidKit buildEmergencyHygieneKit(AidKitBuilder builder, String kitId) {
        builder.reset();
        builder.withId(kitId);
        builder.withName("Emergency Hygiene Kit");
        builder.withCategory("HYGIENE");
        builder.withMinShelfLifeDays(180);
        builder.withTargetHouseholdSize(4);
        builder.addComponent(findComponent("ITM-SOAP"), 2);
        builder.addComponent(findComponent("ITM-FIRSTAID"), 1);
        return builder.build();
    }

    /** Recipe: 2 Thermal Blankets + 1 Weatherproof Tarp, at least 365 days shelf life, for a household of 2. */
    public AidKit buildWinterShelterKit(AidKitBuilder builder, String kitId) {
        builder.reset();
        builder.withId(kitId);
        builder.withName("Winter Shelter Kit");
        builder.withCategory("SHELTER");
        builder.withMinShelfLifeDays(365);
        builder.withTargetHouseholdSize(2);
        builder.addComponent(findComponent("ITM-BLANKET"), 2);
        builder.addComponent(findComponent("ITM-TARP"), 1);
        return builder.build();
    }

    /**
     * Recipe (nested Composite): 1 Family Food Kit + 1 Emergency Hygiene Kit + 1 Thermal Blanket,
     * at least 90 days shelf life, for a household of 4.
     * Missing sub-kits are built first with their own recipe and added to the catalog.
     */
    public AidKit buildFullHouseholdBundle(AidKitBuilder builder, String kitId) {
        InventoryComponent foodKit = catalog.get(FAMILY_FOOD_KIT_ID);
        if (foodKit == null || !foodKit.isKit()) {
            foodKit = buildFamilyFoodKit(builder, FAMILY_FOOD_KIT_ID);
            catalog.put(FAMILY_FOOD_KIT_ID, foodKit);
        }
        InventoryComponent hygieneKit = catalog.get(EMERGENCY_HYGIENE_KIT_ID);
        if (hygieneKit == null || !hygieneKit.isKit()) {
            hygieneKit = buildEmergencyHygieneKit(builder, EMERGENCY_HYGIENE_KIT_ID);
            catalog.put(EMERGENCY_HYGIENE_KIT_ID, hygieneKit);
        }

        builder.reset();
        builder.withId(kitId);
        builder.withName("Full Household Relief Bundle");
        builder.withCategory("MIXED");
        builder.withMinShelfLifeDays(90);
        builder.withTargetHouseholdSize(4);
        builder.addComponent(foodKit, 1);
        builder.addComponent(hygieneKit, 1);
        builder.addComponent(findComponent("ITM-BLANKET"), 1);
        return builder.build();
    }

    private InventoryComponent findComponent(String id) {
        InventoryComponent component = catalog.get(id);
        if (component == null) {
            throw new ValidationException("Unknown inventory component: " + id);
        }
        return component;
    }
}
