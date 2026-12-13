package com.relief.inventory;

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
 * Starter implementation for Module 2: Donations, Inventory & Aid Kits (Owned by Member 2).
 * Uses Composite (InventoryComponent / SupplyItem / AidKit) and Builder (AidKitBuilder / AidKitDirector).
 */
public class DefaultInventoryService implements InventoryService {
    private final Map<String, InventoryComponent> catalog = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;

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

        // Starter preset kits (Member 2 will refactor these to use StandardAidKitBuilder + AidKitDirector!)
        // Both KIT-FOOD-FAM and KIT-HYGIENE-EMG are seeded so AidKitDirector.buildFullHouseholdBundle works on startup.
        assembleCustomKit("KIT-FOOD-FAM", "Family Food Aid Kit", "FOOD",
                Map.of("ITM-RICE", 2, "ITM-BEANS", 2, "ITM-WATER", 2), 90);
        assembleCustomKit("KIT-HYGIENE-EMG", "Emergency Hygiene Kit", "HYGIENE",
                Map.of("ITM-SOAP", 2, "ITM-FIRSTAID", 1), 180);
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
        if (existing instanceof AidKit) {
            throw new ValidationException("Cannot record donation for AidKit ID '" + itemId
                    + "'. Donate individual SupplyItems or assemble a kit instead.");
        }
        if (existing instanceof SupplyItem item) {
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
        // TODO(Member-2): Replace with AidKitDirector + StandardAidKitBuilder recipes
        // (FAMILY_FOOD, EMERGENCY_HYGIENE, WINTER_SHELTER, FULL_HOUSEHOLD_BUNDLE with nested kits!).
        if (presetType == null || presetType.isBlank()) {
            throw new ValidationException("Preset kit type is required.");
        }
        return switch (presetType.toUpperCase()) {
            case "FAMILY_FOOD" -> assembleCustomKit(kitId, "Family Food Aid Kit", "FOOD",
                    Map.of("ITM-RICE", 2, "ITM-BEANS", 2, "ITM-WATER", 2), 90);
            case "EMERGENCY_HYGIENE" -> assembleCustomKit(kitId, "Emergency Hygiene Kit", "HYGIENE",
                    Map.of("ITM-SOAP", 2, "ITM-FIRSTAID", 1), 180);
            case "WINTER_SHELTER" -> assembleCustomKit(kitId, "Winter Shelter Kit", "SHELTER",
                    Map.of("ITM-BLANKET", 2, "ITM-TARP", 1), 365);
            case "FULL_HOUSEHOLD_BUNDLE" -> {
                if (!catalog.containsKey("KIT-FOOD-FAM")) {
                    assemblePresetKit("KIT-FOOD-FAM", "FAMILY_FOOD");
                }
                if (!catalog.containsKey("KIT-HYGIENE-EMG")) {
                    assemblePresetKit("KIT-HYGIENE-EMG", "EMERGENCY_HYGIENE");
                }
                yield assembleCustomKit(kitId, "Full Household Relief Bundle", "MIXED",
                        Map.of("KIT-FOOD-FAM", 1, "KIT-HYGIENE-EMG", 1, "ITM-BLANKET", 1), 90);
            }
            default -> throw new ValidationException("Unknown preset kit type: " + presetType);
        };
    }

    @Override
    public InventoryItemSummary assembleCustomKit(String kitId, String kitName, String category,
                                                  Map<String, Integer> componentQuantities, int minShelfLifeDays) {
        // TODO(Member-2): Construct AidKit using StandardAidKitBuilder and validate expiration against minShelfLifeDays.
        if (kitId == null || kitId.isBlank() || kitName == null || kitName.isBlank()) {
            throw new ValidationException("Kit ID and name are required.");
        }
        if (componentQuantities == null || componentQuantities.isEmpty()) {
            throw new ValidationException("An AidKit must contain at least one component.");
        }
        if (catalog.get(kitId) instanceof SupplyItem) {
            throw new ValidationException("ID '" + kitId + "' already belongs to a SupplyItem.");
        }
        AidKit kit = new AidKit(kitId, kitName, category, minShelfLifeDays);
        for (Map.Entry<String, Integer> entry : componentQuantities.entrySet()) {
            InventoryComponent comp = catalog.get(entry.getKey());
            if (comp == null) {
                throw new ValidationException("Unknown inventory component: " + entry.getKey());
            }
            Integer qtyPerKit = entry.getValue();
            if (qtyPerKit == null || qtyPerKit <= 0) {
                throw new ValidationException("Quantity per kit must be positive for component: " + entry.getKey());
            }
            kit.addComponent(comp, qtyPerKit);
        }
        catalog.put(kitId, kit);
        return toSummary(kit);
    }

    @Override
    public List<InventoryItemSummary> listAllInventory() {
        return catalog.values().stream().map(this::toSummary).toList();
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
        comp.flattenLeafDemands(quantity)
                .forEach((leaf, needed) -> leafDemands.merge(leaf.getId(), needed, Integer::sum));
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
            comp.flattenLeafDemands(quantity).forEach(SupplyItem::release);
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
