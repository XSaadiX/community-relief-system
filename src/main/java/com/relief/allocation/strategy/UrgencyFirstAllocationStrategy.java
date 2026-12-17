package com.relief.allocation.strategy;

import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.RequestSummary;

import java.util.List;
import java.util.Map;

/**
 * GoF Pattern #7 — Strategy (Behavioral, GoF p. 315)
 * Participant: ConcreteStrategy
 * Owned by Member 4.
 *
 * Most urgent first (CRITICAL, HIGH, MEDIUM, LOW), earliest submission breaks ties. Each request receives
 * {@code min(requestedQuantity, remainingStock)}. Protects life-safety needs, but low-urgency partners can
 * receive nothing while a higher-urgency request is outstanding.
 */
public final class UrgencyFirstAllocationStrategy implements AllocationStrategy {
    public static final String NAME = "URGENCY_FIRST";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public AllocationPlan computePlan(List<RequestSummary> approvedRequests, Map<String, Integer> availableStock) {
        List<RequestSummary> ordered = AllocationPlanSupport.copyOf(approvedRequests).stream()
                .sorted(AllocationPlanSupport.URGENCY_THEN_SUBMISSION)
                .toList();
        return AllocationPlanSupport.allocateInOrder(NAME, ordered, availableStock);
    }
}
