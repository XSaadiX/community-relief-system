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
 * First come, first served: the earliest submitted request is satisfied first and each request receives
 * {@code min(requestedQuantity, remainingStock)}. Simple and predictable, but a large early request can
 * starve later (even more urgent) ones when stock is scarce.
 */
public final class FifoAllocationStrategy implements AllocationStrategy {
    public static final String NAME = "FIFO";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public AllocationPlan computePlan(List<RequestSummary> approvedRequests, Map<String, Integer> availableStock) {
        List<RequestSummary> ordered = AllocationPlanSupport.copyOf(approvedRequests).stream()
                .sorted(AllocationPlanSupport.SUBMISSION_ORDER)
                .toList();
        return AllocationPlanSupport.allocateInOrder(NAME, ordered, availableStock);
    }
}
