package com.relief.requests.factory;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.model.RequestSummary;

import java.time.LocalDateTime;

/**
 * GoF Pattern #5 — Factory Method (Creational, GoF p. 107)
 * Participant: Product (Abstract Base Class)
 * Owned by Member 3.
 *
 * TODO(Member-3): Create ConcreteProducts:
 *  - FoodAssistanceRequest (dietary/cold-chain validation)
 *  - HygieneAssistanceRequest (sanitation/medical compliance validation)
 *  - ShelterAssistanceRequest (capacity/weatherproofing validation)
 */
public abstract class AssistanceRequest {
    private final String requestId;
    private final String partnerId;
    private final RequestCategory category;
    private final UrgencyLevel urgency;
    private final int householdCount;
    private final String itemOrKitId;
    private final int requestedQuantity;
    private final String specialNotes;
    private RequestStatus status = RequestStatus.SUBMITTED;
    private String reviewReason = "Pending coordinator verification";
    private final LocalDateTime createdAt = LocalDateTime.now();

    protected AssistanceRequest(String requestId, String partnerId, RequestCategory category,
                                UrgencyLevel urgency, int householdCount,
                                String itemOrKitId, int requestedQuantity, String specialNotes) {
        this.requestId = requestId;
        this.partnerId = partnerId;
        this.category = category;
        this.urgency = urgency;
        this.householdCount = householdCount;
        this.itemOrKitId = itemOrKitId;
        this.requestedQuantity = requestedQuantity;
        this.specialNotes = specialNotes == null ? "" : specialNotes;
    }

    /**
     * Category-specific validation hook implemented by each ConcreteProduct.
     */
    public abstract void validateCategoryRules();

    public String getRequestId() { return requestId; }
    public String getPartnerId() { return partnerId; }
    public RequestCategory getCategory() { return category; }
    public UrgencyLevel getUrgency() { return urgency; }
    public int getHouseholdCount() { return householdCount; }
    public String getItemOrKitId() { return itemOrKitId; }
    public int getRequestedQuantity() { return requestedQuantity; }
    public String getSpecialNotes() { return specialNotes; }
    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }
    public String getReviewReason() { return reviewReason; }
    public void setReviewReason(String reviewReason) { this.reviewReason = reviewReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public RequestSummary toSummary() {
        return new RequestSummary(
                requestId, partnerId, category, urgency, householdCount,
                itemOrKitId, requestedQuantity, status, reviewReason, createdAt
        );
    }
}
