package com.relief.dispatch.state;
import com.relief.shared.enums.DeliveryStatus;
/** Factory for the seven immutable concrete state objects. */
public final class DeliveryStates {
    private DeliveryStates() {}
    public static DeliveryState forStatus(DeliveryStatus s) {
        return switch (s) {
            case PENDING_ASSIGNMENT -> new PendingAssignmentState();
            case ASSIGNED -> new AssignedState();
            case PICKUP_SCHEDULED -> new PickupScheduledState();
            case IN_TRANSIT -> new InTransitState();
            case DELIVERED -> new DeliveredState();
            case CANCELLED -> new CancelledState();
            case FAILED_RETRYABLE -> new FailedDeliveryState();
        };
    }
}
