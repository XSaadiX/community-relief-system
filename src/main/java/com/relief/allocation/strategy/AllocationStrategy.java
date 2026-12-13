package com.relief.allocation.strategy;

import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.RequestSummary;

import java.util.List;
import java.util.Map;

/**
 * GoF Pattern #7 — Strategy (Behavioral, GoF p. 315)
 * Participant: Strategy
 * Owned by Member 4.
 *
 * TODO(Member-4): Implement ConcreteStrategies:
 *  - FifoAllocationStrategy (earliest createdAt first)
 *  - UrgencyFirstAllocationStrategy (CRITICAL -> HIGH -> MEDIUM -> LOW, tie-break FIFO)
 *  - FairShareAllocationStrategy (proportional round-robin / fair-share split when supply < demand)
 */
public interface AllocationStrategy {
    String getName();
    AllocationPlan computePlan(List<RequestSummary> approvedRequests, Map<String, Integer> availableStock);
}
