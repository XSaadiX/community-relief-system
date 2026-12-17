package com.relief.requests.factory;

import com.relief.shared.model.RequestIntakeDTO;

/**
 * GoF Pattern #5 - Factory Method (Creational, GoF p. 107)
 * Participant: ConcreteCreator (Hygiene)
 * Owned by Member 3.
 */
public class HygieneRequestCreator extends AssistanceRequestCreator {
    @Override
    protected AssistanceRequest createRequest(String requestId, RequestIntakeDTO dto) {
        return new HygieneAssistanceRequest(requestId, dto);
    }
}
