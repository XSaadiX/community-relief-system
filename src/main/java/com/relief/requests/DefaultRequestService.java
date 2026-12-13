package com.relief.requests;

import com.relief.requests.factory.AssistanceRequest;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.contracts.RequestService;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;

import java.util.*;

/**
 * Starter implementation for Module 3: Assistance Requests & Verification (Owned by Member 3).
 * Member 3 will plug in Food/Hygiene/Shelter ConcreteCreators (Factory Method) and CSV/JSON/PIPE Adapters (Adapter).
 */
public class DefaultRequestService implements RequestService {
    private final Map<String, AssistanceRequest> requests = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;
    private int sequence = 1;

    public DefaultRequestService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        seedDemoRequests();
    }

    private void seedDemoRequests() {
        RequestSummary r1 = createAndSubmitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.HIGH, 25, "KIT-FOOD-FAM", 20, "Nut-free preferred", "MANUAL"));
        approveRequest(r1.requestId(), "Verified partner quota and household count");

        RequestSummary r2 = createAndSubmitRequest(new RequestIntakeDTO(
                "PART-02", RequestCategory.SHELTER, UrgencyLevel.CRITICAL, 15, "ITM-BLANKET", 30, "Cold wave support", "MANUAL"));
        approveRequest(r2.requestId(), "Urgent shelter verification passed");

        RequestSummary r3 = createAndSubmitRequest(new RequestIntakeDTO(
                "PART-03", RequestCategory.HYGIENE, UrgencyLevel.MEDIUM, 40, "ITM-SOAP", 40, "Community clinic", "MANUAL"));
        approveRequest(r3.requestId(), "Routine replenishment approved");
    }

    @Override
    public RequestSummary createAndSubmitRequest(RequestIntakeDTO dto) {
        if (dto == null || dto.partnerId() == null || dto.partnerId().isBlank()) {
            throw new ValidationException("Partner ID is required.");
        }
        if (dto.requestedQuantity() <= 0) {
            throw new ValidationException("Requested quantity must be positive.");
        }
        String id = String.format("REQ-%03d", sequence++);
        // TODO(Member-3): Delegate creation to FoodRequestCreator / HygieneRequestCreator / ShelterRequestCreator!
        AssistanceRequest req = new AssistanceRequest(
                id, dto.partnerId(), dto.category(), dto.urgency(),
                dto.householdCount(), dto.itemOrKitId(), dto.requestedQuantity(), dto.specialNotes()) {
            @Override
            public void validateCategoryRules() {
                // Starter stub — Member 3 replaces with concrete subclasses!
            }
        };
        req.validateCategoryRules();
        requests.put(id, req);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.REQUEST_SUBMITTED, "RequestService", dto.partnerId(),
                    "Submitted " + id + " (" + dto.category() + ", " + dto.urgency() + ") qty=" + dto.requestedQuantity()));
        }
        return req.toSummary();
    }

    @Override
    public List<RequestSummary> importPartnerBatch(String format, String rawPayload) {
        // TODO(Member-3): Dispatch to CsvPartnerAdapter, JsonPartnerAdapter, or PipeFeedPartnerAdapter!
        throw new UnsupportedOperationException(
                "TODO(Member-3): Wire PartnerRequestImporter adapters for format: " + format);
    }

    @Override
    public RequestSummary approveRequest(String requestId, String reviewerNote) {
        AssistanceRequest req = getOrThrow(requestId);
        req.setStatus(RequestStatus.APPROVED);
        req.setReviewReason(reviewerNote == null || reviewerNote.isBlank() ? "Approved" : reviewerNote);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.REQUEST_APPROVED, "RequestService", req.getPartnerId(),
                    "Approved request " + requestId + ": " + req.getReviewReason()));
        }
        return req.toSummary();
    }

    @Override
    public RequestSummary rejectRequest(String requestId, String rejectionReason) {
        if (rejectionReason == null || rejectionReason.isBlank()) {
            throw new ValidationException("A rejection reason is mandatory.");
        }
        AssistanceRequest req = getOrThrow(requestId);
        req.setStatus(RequestStatus.REJECTED);
        req.setReviewReason(rejectionReason);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.REQUEST_REJECTED, "RequestService", req.getPartnerId(),
                    "Rejected request " + requestId + ": " + rejectionReason));
        }
        return req.toSummary();
    }

    @Override
    public void markAllocated(String requestId) {
        getOrThrow(requestId).setStatus(RequestStatus.ALLOCATED);
    }

    @Override
    public void markFulfilled(String requestId) {
        getOrThrow(requestId).setStatus(RequestStatus.FULFILLED);
    }

    @Override
    public List<RequestSummary> listAllRequests() {
        return requests.values().stream().map(AssistanceRequest::toSummary).toList();
    }

    @Override
    public List<RequestSummary> listApprovedRequests() {
        return requests.values().stream()
                .filter(r -> r.getStatus() == RequestStatus.APPROVED)
                .map(AssistanceRequest::toSummary)
                .toList();
    }

    private AssistanceRequest getOrThrow(String requestId) {
        AssistanceRequest req = requests.get(requestId);
        if (req == null) {
            throw new ValidationException("Unknown request ID: " + requestId);
        }
        return req;
    }
}
