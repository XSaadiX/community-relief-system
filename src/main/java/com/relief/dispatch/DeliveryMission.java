package com.relief.dispatch;

import com.relief.dispatch.state.DeliveryState;
import com.relief.shared.enums.DeliveryStatus;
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
    public void setRetryCount(int retryCount) { this.retryCount = Math.max(0, retryCount); }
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

}
