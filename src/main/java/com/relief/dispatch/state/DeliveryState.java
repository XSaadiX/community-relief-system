package com.relief.dispatch.state;

import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;

import java.time.LocalDateTime;

/**
 * GoF Pattern #10 — State (Behavioral, GoF p. 305)
 * Participant: State
 * Owned by Member 5.
 *
 * TODO(Member-5): Implement ConcreteStates:
 *  - PendingAssignmentState
 *  - AssignedState
 *  - PickupScheduledState
 *  - InTransitState
 *  - DeliveredState (terminal)
 *  - CancelledState (terminal)
 *  - FailedDeliveryState (allows retry -> AssignedState)
 */
public interface DeliveryState {
    DeliveryStatus getStatus();
    void assignVolunteer(DeliveryMission mission, String volunteerId);
    void schedulePickup(DeliveryMission mission, LocalDateTime pickupTime);
    void startTransit(DeliveryMission mission);
    void confirmHandoff(DeliveryMission mission, String recipientSignature);
    void failDelivery(DeliveryMission mission, String reason);
    void cancel(DeliveryMission mission, String reason);
    void retry(DeliveryMission mission, String reason);
}
