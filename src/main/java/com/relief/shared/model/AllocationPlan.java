package com.relief.shared.model;

import java.util.List;

/**
 * Output of running an AllocationStrategy (FIFO, Urgency-First, or Fair-Share).
 */
public record AllocationPlan(
        String strategyName,
        List<AllocationEntry> entries,
        int totalRequested,
        int totalAllocated,
        int fullySatisfiedRequests,
        int partiallyOrUnfulfilledRequests
) {
    public double fulfillmentRatePercent() {
        return totalRequested == 0 ? 100.0 : (totalAllocated * 100.0) / totalRequested;
    }
}
