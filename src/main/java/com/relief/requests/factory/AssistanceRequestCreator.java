package com.relief.requests.factory;

import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 — Factory Method (Creational, GoF p. 107)
 * Participant: Creator
 * Owned by Member 3.
 *
 * TODO(Member-3): Implement ConcreteCreators:
 *  - FoodRequestCreator
 *  - HygieneRequestCreator
 *  - ShelterRequestCreator
 */
public abstract class AssistanceRequestCreator {

    /**
     * Factory Method overridden by subclasses to instantiate concrete request types.
     */
    protected abstract AssistanceRequest createRequest(String requestId, RequestIntakeDTO dto);

    /**
     * Shared intake workflow calling the factory method and enforcing required-field + category validation.
     */
    public final AssistanceRequest processIntake(String requestId, RequestIntakeDTO dto) {
        if (dto == null || dto.partnerId() == null || dto.partnerId().isBlank()) {
            throw new ValidationException("Partner ID is required.");
        }
        if (dto.requestedQuantity() <= 0 || dto.householdCount() <= 0) {
            throw new ValidationException("Household count and requested quantity must be positive.");
        }
        AssistanceRequest request = createRequest(requestId, dto);
        request.validateCategoryRules();
        return request;
    }
}
