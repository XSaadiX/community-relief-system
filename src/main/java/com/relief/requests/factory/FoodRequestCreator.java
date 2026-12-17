package com.relief.requests.factory;

import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteCreator (Food)
 * Owned by Member 3.
 */
public class FoodRequestCreator extends AssistanceRequestCreator {
    @Override
    protected AssistanceRequest createRequest(String requestId, RequestIntakeDTO dto) {
        return new FoodAssistanceRequest(requestId, dto);
    }
}
