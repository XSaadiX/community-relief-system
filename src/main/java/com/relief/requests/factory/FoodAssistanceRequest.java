package com.relief.requests.factory;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

import java.util.Locale;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteProduct (Food)
 * Owned by Member 3.
 */
public class FoodAssistanceRequest extends AssistanceRequest {

    /** Realistic upper bound: at most 4 units per household. */
    private static final int MAX_UNITS_PER_HOUSEHOLD = 4;

    public FoodAssistanceRequest(String requestId, RequestIntakeDTO dto) {
        super(requestId, dto.partnerId(), RequestCategory.FOOD, dto.urgency(),
                dto.householdCount(), dto.itemOrKitId(), dto.requestedQuantity(), dto.specialNotes());
    }

    @Override
    public void validateCategoryRules() {
        if (getRequestedQuantity() > getHouseholdCount() * MAX_UNITS_PER_HOUSEHOLD) {
            throw new ValidationException("Food request " + getRequestId() + ": quantity "
                    + getRequestedQuantity() + " exceeds the realistic limit of "
                    + MAX_UNITS_PER_HOUSEHOLD + " units per household (" + getHouseholdCount()
                    + " households -> max " + (getHouseholdCount() * MAX_UNITS_PER_HOUSEHOLD) + ").");
        }
        String sku = getItemOrKitId();
        if (sku == null || !(sku.startsWith("KIT-FOOD") || sku.startsWith("ITM-"))) {
            throw new ValidationException("Food request " + getRequestId()
                    + ": item/kit ID must start with KIT-FOOD or ITM- but was '" + sku + "'.");
        }
    }

    /** Dietary / cold-chain compliance summary shown in logs and demos. */
    public String getComplianceSummary() {
        String notes = getSpecialNotes().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder("Dietary check: ");
        sb.append(notes.contains("halal") ? "halal required; " : "no halal requirement; ");
        sb.append(notes.contains("nut") ? "nut restriction noted; " : "no allergy flags; ");
        sb.append(notes.contains("cold") || notes.contains("fridge") || notes.contains("frozen")
                ? "COLD-CHAIN handling required." : "ambient storage OK.");
        return sb.toString();
    }
}
