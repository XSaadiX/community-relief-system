package com.relief.requests.factory;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteProduct (Hygiene)
 * Owned by Member 3.
 */
public class HygieneAssistanceRequest extends AssistanceRequest {

    private static final int MAX_QUANTITY = 500;

    public HygieneAssistanceRequest(String requestId, RequestIntakeDTO dto) {
        super(requestId, dto.partnerId(), RequestCategory.HYGIENE, dto.urgency(),
                dto.householdCount(), dto.itemOrKitId(), dto.requestedQuantity(), dto.specialNotes());
    }

    @Override
    public void validateCategoryRules() {
        if (getHouseholdCount() < 1) {
            throw new ValidationException("Hygiene request " + getRequestId() + ": at least 1 household is required.");
        }
        if (getRequestedQuantity() > MAX_QUANTITY) {
            throw new ValidationException("Hygiene request " + getRequestId() + ": quantity "
                    + getRequestedQuantity() + " exceeds the maximum of " + MAX_QUANTITY + ".");
        }
        if (getUrgency() == UrgencyLevel.CRITICAL && getSpecialNotes().isBlank()) {
            throw new ValidationException("Hygiene request " + getRequestId()
                    + ": CRITICAL urgency requires a sanitation note explaining the risk.");
        }
    }
}
