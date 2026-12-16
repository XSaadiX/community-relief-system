package com.relief.requests.factory;

import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteCreator (Shelter)
 * Owned by Member 3.
 */
public class ShelterRequestCreator extends AssistanceRequestCreator {
    @Override
    protected AssistanceRequest createRequest(String requestId, RequestIntakeDTO dto) {
        return new ShelterAssistanceRequest(requestId, dto);
    }
}
