package com.relief.requests;

import com.relief.requests.adapter.CsvPartnerAdapter;
import com.relief.requests.adapter.JsonPartnerAdapter;
import com.relief.requests.adapter.PartnerRequestImporter;
import com.relief.requests.adapter.PipeFeedPartnerAdapter;
import com.relief.requests.factory.AssistanceRequest;
import com.relief.requests.factory.AssistanceRequestCreator;
import com.relief.requests.factory.FoodRequestCreator;
import com.relief.requests.factory.HygieneRequestCreator;
import com.relief.requests.factory.ShelterRequestCreator;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.contracts.RequestService;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;

import java.util.*;

/**
 * Module 3: Assistance Requests & Verification (Owned by Member 3).
 * Uses Factory Method (Food/Hygiene/Shelter creators) to build typed requests and
 * Adapter (CSV/JSON/PIPE importers) to translate partner feeds into canonical RequestIntakeDTOs.
 */
public class DefaultRequestService implements RequestService {
    private final Map<String, AssistanceRequest> requests = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;
    private final Map<RequestCategory, AssistanceRequestCreator> creators = new EnumMap<>(RequestCategory.class);
    private final Map<String, PartnerRequestImporter> importers = new LinkedHashMap<>();
    private int sequence = 1;

    public DefaultRequestService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        // Factory Method: one ConcreteCreator per category
        creators.put(RequestCategory.FOOD, new FoodRequestCreator());
        creators.put(RequestCategory.HYGIENE, new HygieneRequestCreator());
        creators.put(RequestCategory.SHELTER, new ShelterRequestCreator());
        // Adapter: one adapter per external partner format
        registerImporter(new CsvPartnerAdapter());
        registerImporter(new JsonPartnerAdapter());
        registerImporter(new PipeFeedPartnerAdapter());
        seedDemoRequests();
    }

    private void registerImporter(PartnerRequestImporter importer) {
        importers.put(importer.getSupportedFormat().toUpperCase(), importer);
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
        if (dto.category() == null || dto.urgency() == null) {
            throw new ValidationException("Category and urgency are required.");
        }
        AssistanceRequestCreator creator = creators.get(dto.category());
        String id = String.format("REQ-%03d", sequence);
        AssistanceRequest req = creator.processIntake(id, dto); // Factory Method + validation
        sequence++; // only consume an ID after the request passed validation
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
        if (format == null || format.isBlank()) {
            throw new ValidationException("Import format is required (CSV, JSON or PIPE).");
        }
        PartnerRequestImporter importer = importers.get(format.trim().toUpperCase());
        if (importer == null) {
            throw new ValidationException("Unsupported import format '" + format
                    + "'. Supported formats: " + String.join(", ", importers.keySet()) + ".");
        }
        List<RequestIntakeDTO> dtos = importer.importRequests(rawPayload); // Adapter

        // All-or-nothing: dry-run every row through its Factory Method first,
        // so one bad row never leaves a half-imported batch behind.
        for (int i = 0; i < dtos.size(); i++) {
            RequestIntakeDTO dto = dtos.get(i);
            if (dto.category() == null || dto.urgency() == null) {
                throw new ValidationException("Row " + (i + 1) + ": category and urgency are required.");
            }
            try {
                creators.get(dto.category()).processIntake("DRY-RUN", dto);
            } catch (ValidationException e) {
                throw new ValidationException("Import rejected at row " + (i + 1) + ": " + e.getMessage());
            }
        }

        List<RequestSummary> created = new ArrayList<>();
        for (RequestIntakeDTO dto : dtos) {
            created.add(createAndSubmitRequest(dto));
        }
        return created;
    }

    @Override
    public RequestSummary approveRequest(String requestId, String reviewerNote) {
        AssistanceRequest req = getOrThrow(requestId);
        if (req.getStatus() != RequestStatus.SUBMITTED) {
            throw new InvalidStateTransitionException(
                    "Cannot approve request " + requestId + " in status " + req.getStatus() + " (must be SUBMITTED).");
        }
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
        if (req.getStatus() != RequestStatus.SUBMITTED) {
            throw new InvalidStateTransitionException(
                    "Cannot reject request " + requestId + " in status " + req.getStatus() + " (must be SUBMITTED).");
        }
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
        AssistanceRequest req = getOrThrow(requestId);
        if (req.getStatus() != RequestStatus.APPROVED) {
            throw new InvalidStateTransitionException(
                    "Cannot mark request " + requestId + " ALLOCATED from status " + req.getStatus() + ".");
        }
        req.setStatus(RequestStatus.ALLOCATED);
    }

    @Override
    public void markFulfilled(String requestId) {
        AssistanceRequest req = getOrThrow(requestId);
        if (req.getStatus() != RequestStatus.ALLOCATED) {
            throw new InvalidStateTransitionException(
                    "Cannot mark request " + requestId + " FULFILLED from status " + req.getStatus() + ".");
        }
        req.setStatus(RequestStatus.FULFILLED);
    }

    @Override
    public void revertToApproved(String requestId) {
        AssistanceRequest req = getOrThrow(requestId);
        if (req.getStatus() != RequestStatus.ALLOCATED) {
            throw new InvalidStateTransitionException(
                    "Cannot revert request " + requestId + " to APPROVED from status " + req.getStatus() + ".");
        }
        req.setStatus(RequestStatus.APPROVED);
    }

    @Override
    public void revertToAllocated(String requestId) {
        AssistanceRequest req = getOrThrow(requestId);
        if (req.getStatus() != RequestStatus.FULFILLED && req.getStatus() != RequestStatus.APPROVED) {
            throw new InvalidStateTransitionException(
                    "Cannot revert request " + requestId + " to ALLOCATED from status " + req.getStatus() + ".");
        }
        req.setStatus(RequestStatus.ALLOCATED);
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
