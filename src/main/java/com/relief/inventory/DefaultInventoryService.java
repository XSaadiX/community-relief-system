package com.relief.inventory;

import com.relief.inventory.builder.AidKitBuilder;
import com.relief.inventory.builder.AidKitDirector;
import com.relief.inventory.builder.StandardAidKitBuilder;
import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.InventoryComponent;
import com.relief.inventory.composite.SupplyItem;
import com.relief.shared.contracts.InventoryService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.OverAllocationException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;

import java.time.LocalDate;
import java.util.*;

/**
 * Module 2: Donations, Inventory & Aid Kits (Owned by Member 2).
 *
 * Client of both patterns:
 *  - Composite: every catalog entry is an InventoryComponent (Leaf = SupplyItem, Composite = AidKit),
 *    so stock, expiry and reservations work the same way for items and for nested kits.
 *  - Builder: preset kits are made by the Director (AidKitDirector.construct), custom kits by
 *    calling the ConcreteBuilder (StandardAidKitBuilder) step by step.
 */
public class DefaultInventoryService implements InventoryService {
    private final Map<String, InventoryComponent> catalog = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;
    private final AidKitDirector director = new AidKitDirector(catalog, new StandardAidKitBuilder());

    public DefaultInventoryService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        seedDemoInventory();
    }

    private void seedDemoInventory() {
        // Fictional demo warehouse supplies
        recordDonation("ITM-RICE", "Fortified Rice Pack (5kg)", "FOOD", 120, LocalDate.now().plusMonths(10), "A-01");
        recordDonation("ITM-BEANS", "Canned Beans Carton", "FOOD", 90, LocalDate.now().plusMonths(14), "A-02");
        recordDonation("ITM-WATER", "Purified Water Case (12L)", "FOOD", 150, LocalDate.now().plusMonths(12), "A-03");
        recordDonation("ITM-SOAP", "Antiseptic Soap Pack", "HYGIENE", 200, LocalDate.now().plusMonths(24), "B-01");
        recordDonation("ITM-FIRSTAID", "Basic First-Aid Pouch", "HYGIENE", 80, LocalDate.now().plusMonths(18), "B-02");
        recordDonation("ITM-BLANKET", "Thermal Wool Blanket", "SHELTER", 65, LocalDate.now().plusYears(5), "C-01");
        recordDonation("ITM-TARP", "Weatherproof Shelter Tarp", "SHELTER", 40, LocalDate.now().plusYears(4), "C-02");

        // Both sub-kits exist from startup, so the nested household bundle can be built straight away.
        seedPresetKit(AidKitDirector.FAMILY_FOOD_KIT_ID, "FAMILY_FOOD");
        seedPresetKit(AidKitDirector.EMERGENCY_HYGIENE_KIT_ID, "EMERGENCY_HYGIENE");
    }

    private void seedPresetKit(String id, String type) {
        catalog.put(id, director.construct(type, id));
    }

    @Override
    public InventoryItemSummary recordDonation(String itemId, String name, String category,
                                               int quantity, LocalDate expirationDate, String warehouseBin) {
        if (itemId == null || itemId.isBlank()) {
            throw new ValidationException("Item ID is required.");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Item name is required.");
        }
        if (quantity <= 0) {
            throw new ValidationException("Donation quantity must be positive.");
        }
        InventoryComponent existing = catalog.get(itemId);
        if (existing != null && existing.isKit()) {
            throw new ValidationException("Cannot record donation for AidKit ID '" + itemId
                    + "'. Donate individual SupplyItems or assemble a kit instead.");
        }
        if (existing != null) {
            SupplyItem item = (SupplyItem) existing;
            item.mergeBatch(quantity, expirationDate, warehouseBin);
        } else {
            catalog.put(itemId, new SupplyItem(itemId, name, category, quantity, expirationDate, warehouseBin));
        }
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.DONATION_RECORDED, "InventoryService", null,
                    "Recorded donation: +" + quantity + " of " + name + " (" + itemId + ")"));
        }
        return toSummary(catalog.get(itemId));
    }

    @Override
    public InventoryItemSummary assemblePresetKit(String kitId, String presetType) {
        ensureKitIdIsFree(kitId);
        return saveKit(director.construct(presetType, kitId));
    }

    @Override
    public InventoryItemSummary assembleCustomKit(String kitId, String kitName, String category,
                                                  Map<String, Integer> componentQuantities, int minShelfLifeDays) {
        ensureKitIdIsFree(kitId);
        if (componentQuantities == null || componentQuantities.isEmpty()) {
            throw new ValidationException("An AidKit must contain at least one component.");
        }
        AidKitBuilder builder = new StandardAidKitBuilder()
                .withId(kitId)
                .withName(kitName)
                .withCategory(category)
                .withMinShelfLifeDays(minShelfLifeDays);
        for (Map.Entry<String, Integer> entry : componentQuantities.entrySet()) {
            InventoryComponent comp = catalog.get(entry.getKey());
            if (comp == null) {
                throw new ValidationException("Unknown inventory component: " + entry.getKey());
            }
            Integer qtyPerKit = entry.getValue();
            if (qtyPerKit == null || qtyPerKit <= 0) {
                throw new ValidationException("Quantity per kit must be positive for component: " + entry.getKey());
            }
            builder.addComponent(comp, qtyPerKit);
        }
        return saveKit(builder.build());
    }

    /** Kits may be rebuilt under the same ID, but a kit must never replace a SupplyItem. */
    private void ensureKitIdIsFree(String kitId) {
        InventoryComponent existing = kitId == null ? null : catalog.get(kitId.trim());
        if (existing != null && !existing.isKit()) {
            throw new ValidationException("ID '" + kitId + "' already belongs to a SupplyItem.");
        }
    }

    private InventoryItemSummary saveKit(AidKit kit) {
        catalog.put(kit.getId(), kit);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.KIT_ASSEMBLED, "InventoryService", null,
                    "Assembled aid kit: " + kit.getName() + " (" + kit.getId() + ")"));
        }
        return toSummary(kit);
    }

    @Override
    public List<InventoryItemSummary> listAllInventory() {
        List<InventoryItemSummary> result = new ArrayList<>();
        for (InventoryComponent comp : catalog.values()) {
            result.add(toSummary(comp));
        }
        return result;
    }

    @Override
    public Map<String, Integer> getAvailableStockMap() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (InventoryComponent comp : catalog.values()) {
            map.put(comp.getId(), comp.getAvailableQuantity());
        }
        return map;
    }

    @Override
    public Map<String, Integer> resolveLeafDemand(String itemOrKitId, int quantity) {
        if (quantity <= 0) {
            return Collections.emptyMap();
        }
        InventoryComponent comp = catalog.get(itemOrKitId);
        if (comp == null) {
            return Map.of(itemOrKitId, quantity);
        }
        Map<String, Integer> leafDemands = new LinkedHashMap<>();
        for (Map.Entry<SupplyItem, Integer> entry : comp.flattenLeafDemands(quantity).entrySet()) {
            leafDemands.put(entry.getKey().getId(), entry.getValue());
        }
        return leafDemands;
    }

    @Override
    public void reserveStock(String itemOrKitId, int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("Reservation quantity must be positive.");
        }
        InventoryComponent comp = catalog.get(itemOrKitId);
        if (comp == null) {
            throw new OverAllocationException("Item or kit not found: " + itemOrKitId);
        }
        // Flatten total leaf demands first so shared leaves across nested kits are checked atomically
        Map<SupplyItem, Integer> totalLeafDemands = comp.flattenLeafDemands(quantity);
        for (Map.Entry<SupplyItem, Integer> entry : totalLeafDemands.entrySet()) {
            SupplyItem leaf = entry.getKey();
            int needed = entry.getValue();
            if (leaf.getAvailableQuantity() < needed) {
                throw new OverAllocationException("Insufficient stock for " + leaf.getName()
                        + " (" + leaf.getId() + ") while reserving " + quantity + "x " + comp.getId()
                        + ": needed " + needed + ", available " + leaf.getAvailableQuantity());
            }
        }
        // All leaves verified — now deduct atomically with zero risk of partial deduction
        for (Map.Entry<SupplyItem, Integer> entry : totalLeafDemands.entrySet()) {
            entry.getKey().reserve(entry.getValue());
        }
        if (eventPublisher != null && comp.getAvailableQuantity() < 15) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.STOCK_LOW, "InventoryService", null,
                    "Low stock alert for " + comp.getName() + " (" + comp.getId() + "): "
                            + comp.getAvailableQuantity() + " remaining."));
        }
    }

    @Override
    public void releaseStock(String itemOrKitId, int quantity) {
        if (quantity <= 0) {
            return;
        }
        InventoryComponent comp = catalog.get(itemOrKitId);
        if (comp != null) {
            for (Map.Entry<SupplyItem, Integer> entry : comp.flattenLeafDemands(quantity).entrySet()) {
                entry.getKey().release(entry.getValue());
            }
        }
    }

    @Override
    public String renderInventoryTree() {
        StringBuilder sb = new StringBuilder("=== WAREHOUSE INVENTORY & AID KIT TREE ===\n");
        for (InventoryComponent comp : catalog.values()) {
            sb.append(comp.describe(0)).append("\n");
        }
        return sb.toString();
    }

    private InventoryItemSummary toSummary(InventoryComponent c) {
        return new InventoryItemSummary(
                c.getId(), c.getName(), c.getCategory(), c.isKit(),
                c.getAvailableQuantity(), c.getEarliestExpirationDate(), c.describe(0));
    }
}
