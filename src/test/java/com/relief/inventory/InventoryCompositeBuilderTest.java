package com.relief.inventory;

import com.relief.inventory.builder.AidKitDirector;
import com.relief.inventory.builder.StandardAidKitBuilder;
import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;
import com.relief.inventory.composite.SupplyItem;
import com.relief.notifications.observer.ReliefEventBus;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.OverAllocationException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.ReliefEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Member 2 tests: Composite (SupplyItem / AidKit, nested kits) and Builder (StandardAidKitBuilder / AidKitDirector).
 */
class InventoryCompositeBuilderTest {

    private static final LocalDate IN_ONE_YEAR = LocalDate.now().plusYears(1);

    private static SupplyItem item(String id, int qty, LocalDate expiry) {
        return new SupplyItem(id, id, "TEST", qty, expiry, "T-01");
    }

    /** Catalog with the same item IDs the Director recipes use. */
    private static Map<String, InventoryComponent> standardCatalog() {
        Map<String, InventoryComponent> catalog = new LinkedHashMap<>();
        for (String id : new String[]{"ITM-RICE", "ITM-BEANS", "ITM-WATER", "ITM-SOAP", "ITM-FIRSTAID"}) {
            catalog.put(id, item(id, 100, IN_ONE_YEAR));
        }
        catalog.put("ITM-BLANKET", item("ITM-BLANKET", 100, LocalDate.now().plusYears(5)));
        catalog.put("ITM-TARP", item("ITM-TARP", 100, LocalDate.now().plusYears(5)));
        return catalog;
    }

    @Test
    void compositeComputesBuildableKitCountFromLimitingLeaf() {
        SupplyItem rice = item("RICE", 20, IN_ONE_YEAR);   // 20 / 2 = 10 kits
        SupplyItem water = item("WATER", 9, IN_ONE_YEAR);  // 9 / 3 = 3 kits  <- limiting leaf
        AidKit kit = new AidKit("KIT-A", "Kit A", "FOOD", 30);
        kit.addComponent(rice, 2);
        kit.addComponent(water, 3);

        assertEquals(3, kit.getAvailableQuantity());

        water.addQuantity(21); // 30 / 3 = 10 kits, now both leaves allow 10
        assertEquals(10, kit.getAvailableQuantity());
    }

    @Test
    void nestedAidKitComputesEarliestExpirationRecursively() {
        LocalDate soonest = LocalDate.now().plusDays(40);
        SupplyItem rice = item("RICE", 10, LocalDate.now().plusMonths(8));
        SupplyItem soap = item("SOAP", 10, soonest);              // deepest level holds the earliest date
        SupplyItem blanket = item("BLANKET", 10, LocalDate.now().plusYears(3));

        AidKit hygiene = new AidKit("KIT-H", "Hygiene", "HYGIENE", 0);
        hygiene.addComponent(soap, 1);
        AidKit food = new AidKit("KIT-F", "Food", "FOOD", 0);
        food.addComponent(rice, 1);
        AidKit household = new AidKit("KIT-HH", "Household", "MIXED", 0);
        household.addComponent(food, 1);
        household.addComponent(hygiene, 1);
        household.addComponent(blanket, 1);

        assertEquals(soonest, household.getEarliestExpirationDate());
        assertFalse(household.isExpired());
        assertTrue(household.expiresWithinDays(45));
        assertFalse(household.expiresWithinDays(30));
    }

    @Test
    void reservingNestedKitDecrementsAllLeafItemsAtomically() {
        DefaultInventoryService service = new DefaultInventoryService(null);
        service.assemblePresetKit("KIT-FULL-HOUSEHOLD", "FULL_HOUSEHOLD_BUNDLE");
        Map<String, Integer> before = service.getAvailableStockMap();

        service.reserveStock("KIT-FULL-HOUSEHOLD", 5);

        Map<String, Integer> after = service.getAvailableStockMap();
        // per bundle: food kit (2 rice, 2 beans, 2 water) + hygiene kit (2 soap, 1 first aid) + 1 blanket
        assertEquals(before.get("ITM-RICE") - 10, after.get("ITM-RICE"));
        assertEquals(before.get("ITM-BEANS") - 10, after.get("ITM-BEANS"));
        assertEquals(before.get("ITM-WATER") - 10, after.get("ITM-WATER"));
        assertEquals(before.get("ITM-SOAP") - 10, after.get("ITM-SOAP"));
        assertEquals(before.get("ITM-FIRSTAID") - 5, after.get("ITM-FIRSTAID"));
        assertEquals(before.get("ITM-BLANKET") - 5, after.get("ITM-BLANKET"));
        assertEquals(before.get("ITM-TARP"), after.get("ITM-TARP"), "Tarp is not part of the bundle");

        assertEquals(Map.of("ITM-RICE", 4, "ITM-BEANS", 4, "ITM-WATER", 4,
                        "ITM-SOAP", 4, "ITM-FIRSTAID", 2, "ITM-BLANKET", 2),
                service.resolveLeafDemand("KIT-FULL-HOUSEHOLD", 2));

        service.releaseStock("KIT-FULL-HOUSEHOLD", 5);
        assertEquals(before, service.getAvailableStockMap(), "Releasing must restore every leaf");
    }

    @Test
    void overAllocatingKitThrowsOverAllocationWithoutPartialDeduction() {
        DefaultInventoryService service = new DefaultInventoryService(null);
        service.assemblePresetKit("KIT-FULL-HOUSEHOLD", "FULL_HOUSEHOLD_BUNDLE");
        int buildable = service.getAvailableStockMap().get("KIT-FULL-HOUSEHOLD");
        Map<String, Integer> before = service.getAvailableStockMap();

        assertThrows(OverAllocationException.class,
                () -> service.reserveStock("KIT-FULL-HOUSEHOLD", buildable + 1));

        assertEquals(before, service.getAvailableStockMap(), "No leaf may change when the reservation fails");
    }

    @Test
    void builderRejectsEmptyKitOrExpiredComponent() {
        StandardAidKitBuilder builder = new StandardAidKitBuilder();

        assertThrows(ValidationException.class,
                () -> builder.withId("KIT-EMPTY").withName("Empty").build(), "A kit needs at least one component");

        SupplyItem expired = item("OLD-MILK", 10, LocalDate.now().minusDays(1));
        assertTrue(expired.isExpired());
        assertThrows(ValidationException.class,
                () -> builder.withId("KIT-BAD").withName("Bad").addComponent(expired, 1).build());

        SupplyItem shortLife = item("BREAD", 10, LocalDate.now().plusDays(10));
        assertThrows(ValidationException.class, () -> builder.withId("KIT-SHORT").withName("Short")
                .withMinShelfLifeDays(30).addComponent(shortLife, 1).build(), "10 days left < 30 required");

        assertThrows(ValidationException.class,
                () -> builder.withName("No ID").addComponent(item("X", 1, null), 1).build());
    }

    @Test
    void directorBuildsAllFourPresetKitsIncludingNestedBundle() {
        Map<String, InventoryComponent> catalog = standardCatalog();
        StandardAidKitBuilder builder = new StandardAidKitBuilder();
        AidKitDirector director = new AidKitDirector(catalog, builder);

        AidKit food = director.buildFamilyFoodKit(builder, "KIT-FOOD-TEST");
        assertEquals(3, food.getComponents().size());
        assertEquals(4, food.getTargetHouseholdSize());
        assertEquals(90, food.getMinShelfLifeDays());

        AidKit hygiene = director.buildEmergencyHygieneKit(builder, "KIT-HYG-TEST");
        assertEquals(Map.of(catalog.get("ITM-SOAP"), 2, catalog.get("ITM-FIRSTAID"), 1), hygiene.getComponents());

        AidKit winter = director.buildWinterShelterKit(builder, "KIT-WINTER");
        assertEquals(2, winter.getTargetHouseholdSize());
        assertEquals(50, winter.getAvailableQuantity(), "100 blankets / 2 per kit");

        // Sub-kits are not in the catalog yet, so the Director must build and register them first.
        assertFalse(catalog.containsKey(AidKitDirector.FAMILY_FOOD_KIT_ID));
        AidKit bundle = director.buildFullHouseholdBundle(builder, "KIT-FULL-HOUSEHOLD");
        assertInstanceOf(AidKit.class, catalog.get(AidKitDirector.FAMILY_FOOD_KIT_ID));
        assertInstanceOf(AidKit.class, catalog.get(AidKitDirector.EMERGENCY_HYGIENE_KIT_ID));
        assertTrue(bundle.getComponents().containsKey(catalog.get(AidKitDirector.FAMILY_FOOD_KIT_ID)));
        assertTrue(bundle.getComponents().containsKey(catalog.get("ITM-BLANKET")));
        assertEquals(50, bundle.getAvailableQuantity(), "Limited by 100 soap / 2 per bundle");
    }

    @Test
    void nestedQuantitiesBelongToTheirOwnHeaderLines() {
        DefaultInventoryService service = new DefaultInventoryService(null);
        String tree = service.assemblePresetKit("KIT-BUNDLE", "FULL_HOUSEHOLD_BUNDLE").description();
        String food = tree.lines().filter(line -> line.contains("[AidKit] Family Food")).findFirst().orElseThrow();
        String water = tree.lines().filter(line -> line.contains("Purified Water")).findFirst().orElseThrow();

        assertTrue(food.endsWith("[x1 per kit]"), food);
        assertTrue(water.endsWith("[x2 per kit]"), water);
    }

    @Test
    void abortedPresetCannotLeakComponentsIntoNextKit() {
        Map<String, InventoryComponent> catalog = standardCatalog();
        catalog.remove("ITM-BEANS"); // The food recipe adds rice before this lookup fails.
        AidKitDirector director = new AidKitDirector(catalog, new StandardAidKitBuilder());

        assertThrows(ValidationException.class,
                () -> director.construct("FAMILY_FOOD", "KIT-FAILED"));
        AidKit hygiene = director.construct("EMERGENCY_HYGIENE", "KIT-NEXT");

        assertEquals(Map.of(catalog.get("ITM-SOAP"), 2, catalog.get("ITM-FIRSTAID"), 1),
                hygiene.getComponents());
    }

    @Test
    void successfulKitSavesPublishOnlyAfterTheKitIsVisible() {
        ReliefEventBus bus = new ReliefEventBus();
        List<ReliefEvent> events = new ArrayList<>();
        bus.subscribe(event -> {
            if (event.type() == ReliefEventType.KIT_ASSEMBLED) {
                events.add(event);
            }
        });
        DefaultInventoryService service = new DefaultInventoryService(bus);
        assertTrue(events.isEmpty(), "Seed kits should not appear as new assemblies");

        List<Boolean> visibleAtNotification = new ArrayList<>();
        bus.subscribe(event -> {
            if (event.type() == ReliefEventType.KIT_ASSEMBLED) {
                visibleAtNotification.add(service.getAvailableStockMap().keySet().stream()
                        .anyMatch(id -> event.message().endsWith("(" + id + ")")));
            }
        });

        service.assemblePresetKit("KIT-NEW-PRESET", "FULL_HOUSEHOLD_BUNDLE");
        service.assembleCustomKit("KIT-NEW-CUSTOM", "Rice kit", "FOOD", Map.of("ITM-RICE", 2), 0);
        assertThrows(ValidationException.class,
                () -> service.assembleCustomKit("KIT-BAD", "Bad kit", "FOOD", Map.of("MISSING", 1), 0));

        assertEquals(2, events.size());
        assertTrue(events.get(0).message().contains("KIT-NEW-PRESET"));
        assertTrue(events.get(1).message().contains("KIT-NEW-CUSTOM"));
        assertEquals(List.of(true, true), visibleAtNotification);
    }
}
