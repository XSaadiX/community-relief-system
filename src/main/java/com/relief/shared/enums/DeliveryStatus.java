package com.relief.shared.enums;

/**
 * Lifecycle states of a DeliveryMission managed via the State pattern (Member 5).
 */
public enum DeliveryStatus {
    PENDING_ASSIGNMENT,
    ASSIGNED,
    PICKUP_SCHEDULED,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED,
    FAILED_RETRYABLE
}
