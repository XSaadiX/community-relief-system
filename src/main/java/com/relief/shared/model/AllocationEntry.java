package com.relief.shared.model;

/**
 * Single line item inside an AllocationPlan (Member 4 -> Member 5 -> Member 6).
 */
public record AllocationEntry(
        String allocationId,
        String requestId,
        String partnerId,
        String itemOrKitId,
        int requestedQuantity,
        int allocatedQuantity
) {
    public boolean isFullyAllocated() {
        return allocatedQuantity >= requestedQuantity;
    }

    public int shortfall() {
        return Math.max(0, requestedQuantity - allocatedQuantity);
    }
}
