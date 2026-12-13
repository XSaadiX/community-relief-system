package com.relief.dispatch;

import com.relief.dispatch.state.DeliveryState;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.model.DeliverySummary;

import java.time.LocalDateTime;

/**
 * GoF Pattern #10 — State Context & Pattern #9 — Command Receiver (Owned by Member 5).
 */
public class DeliveryMission {
    private final String missionId;
    private final String allocationId;
    private final String requestId;
    private final String partnerId;
    private final String itemOrKitId;
    private final int quantity;

    private DeliveryState currentState;
    private String assignedVolunteerId;
    private LocalDateTime scheduledPickupTime;
    private int retryCount;
    private String lastAuditNote = "Mission created";

    public DeliveryMission(String missionId, String allocationId, String requestId,
                           String partnerId, String itemOrKitId, int quantity,
                           DeliveryState initialState) {
        this.missionId = missionId;
        this.allocationId = allocationId;
        this.requestId = requestId;
        this.partnerId = partnerId;
        this.itemOrKitId = itemOrKitId;
        this.quantity = quantity;
        this.currentState = initialState;
    }

    public String getMissionId() { return missionId; }
    public String getAllocationId() { return allocationId; }
    public String getRequestId() { return requestId; }
    public String getPartnerId() { return partnerId; }
    public String getItemOrKitId() { return itemOrKitId; }
    public int getQuantity() { return quantity; }
    public DeliveryState getCurrentState() { return currentState; }
    public void setCurrentState(DeliveryState nextState) { this.currentState = nextState; }
    public String getAssignedVolunteerId() { return assignedVolunteerId; }
    public void setAssignedVolunteerId(String volunteerId) { this.assignedVolunteerId = volunteerId; }
    public LocalDateTime getScheduledPickupTime() { return scheduledPickupTime; }
    public void setScheduledPickupTime(LocalDateTime time) { this.scheduledPickupTime = time; }
    public int getRetryCount() { return retryCount; }
    public void incrementRetryCount() { this.retryCount++; }
    public void decrementRetryCount() { if (this.retryCount > 0) this.retryCount--; }
    public String getLastAuditNote() { return lastAuditNote; }
    public void setLastAuditNote(String note) { this.lastAuditNote = note; }

    public DeliverySummary toSummary() {
        return new DeliverySummary(
                missionId, allocationId, requestId, partnerId, itemOrKitId, quantity,
                assignedVolunteerId,
                currentState == null ? DeliveryStatus.PENDING_ASSIGNMENT : currentState.getStatus(),
                scheduledPickupTime, retryCount, lastAuditNote
        );
    }

    /**
     * Helper starter state so the skeleton compiles before Member 5 adds all 7 ConcreteStates.
     */
    public static DeliveryState starterPendingState() {
        return new DeliveryState() {
            @Override public DeliveryStatus getStatus() { return DeliveryStatus.PENDING_ASSIGNMENT; }
            @Override public void assignVolunteer(DeliveryMission m, String v) { m.setAssignedVolunteerId(v); m.setLastAuditNote("Assigned " + v); }
            @Override public void schedulePickup(DeliveryMission m, LocalDateTime t) { throw new InvalidStateTransitionException("Assign a volunteer first."); }
            @Override public void startTransit(DeliveryMission m) { throw new InvalidStateTransitionException("Schedule pickup first."); }
            @Override public void confirmHandoff(DeliveryMission m, String sig) { throw new InvalidStateTransitionException("Mission is not in transit."); }
            @Override public void failDelivery(DeliveryMission m, String r) { throw new InvalidStateTransitionException("Mission has not started."); }
            @Override public void cancel(DeliveryMission m, String r) {
                m.setLastAuditNote("Cancelled: " + r);
                m.setCurrentState(new DeliveryState() {
                    @Override public DeliveryStatus getStatus() { return DeliveryStatus.CANCELLED; }
                    @Override public void assignVolunteer(DeliveryMission m2, String v) { throw new InvalidStateTransitionException("Mission is cancelled."); }
                    @Override public void schedulePickup(DeliveryMission m2, LocalDateTime t) { throw new InvalidStateTransitionException("Mission is cancelled."); }
                    @Override public void startTransit(DeliveryMission m2) { throw new InvalidStateTransitionException("Mission is cancelled."); }
                    @Override public void confirmHandoff(DeliveryMission m2, String sig) { throw new InvalidStateTransitionException("Mission is cancelled."); }
                    @Override public void failDelivery(DeliveryMission m2, String r2) { throw new InvalidStateTransitionException("Mission is cancelled."); }
                    @Override public void cancel(DeliveryMission m2, String r2) { throw new InvalidStateTransitionException("Mission is already cancelled."); }
                    @Override public void retry(DeliveryMission m2, String r2) { throw new InvalidStateTransitionException("Cancelled missions cannot be retried."); }
                });
            }
            @Override public void retry(DeliveryMission m, String r) { throw new InvalidStateTransitionException("Only failed missions can be retried."); }
        };
    }
}
