package com.relief.requests.factory;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteProduct (Shelter)
 * Owned by Member 3.
 */
public class ShelterAssistanceRequest extends AssistanceRequest {

    public ShelterAssistanceRequest(String requestId, RequestIntakeDTO dto) {
        super(requestId, dto.partnerId(), RequestCategory.SHELTER, dto.urgency(),
                dto.householdCount(), dto.itemOrKitId(), dto.requestedQuantity(), dto.specialNotes());
    }

    @Override
    public void validateCategoryRules() {
        if (getHouseholdCount() < 1) {
            throw new ValidationException("Shelter request " + getRequestId() + ": at least 1 household is required.");
        }
        if (getRequestedQuantity() < 1) {
            throw new ValidationException("Shelter request " + getRequestId() + ": quantity must be at least 1.");
        }
        if (getUrgency() == UrgencyLevel.CRITICAL && getSpecialNotes().isBlank()) {
            throw new ValidationException("Shelter request " + getRequestId()
                    + ": CRITICAL urgency requires notes describing the shelter condition / weather hazard.");
        }
    }
}
