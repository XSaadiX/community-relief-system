package com.relief.shared.contracts;

import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;

import java.util.List;

/**
 * Contract for Module 3: Assistance Requests & Verification (Owned by Member 3).
 * Backed by Factory Method (AssistanceRequestCreator) and Adapter (PartnerRequestImporter).
 */
public interface RequestService {
    RequestSummary createAndSubmitRequest(RequestIntakeDTO dto);

    /**
     * Imports external partner records using the appropriate format Adapter ("CSV", "JSON", "PIPE").
     */
    List<RequestSummary> importPartnerBatch(String format, String rawPayload);

    /**
     * SUBMITTED -> APPROVED. Any other current status throws InvalidStateTransitionException.
     */
    RequestSummary approveRequest(String requestId, String reviewerNote);

    /**
     * SUBMITTED -> REJECTED (reason mandatory). Any other current status throws InvalidStateTransitionException.
     */
    RequestSummary rejectRequest(String requestId, String rejectionReason);

    /** APPROVED -> ALLOCATED (called by the Facade after a committed allocation). */
    void markAllocated(String requestId);

    /** ALLOCATED -> FULFILLED (called by the Facade after a confirmed handoff). */
    void markFulfilled(String requestId);

    /**
     * ALLOCATED -> APPROVED. Used by the Facade when an allocation is rolled back (Memento)
     * or its delivery mission is cancelled, so the request can be re-allocated later.
     */
    void revertToApproved(String requestId);

    /**
     * FULFILLED -> ALLOCATED, or APPROVED -> ALLOCATED. Used by the Facade when a dispatch command
     * (ConfirmHandoff / CancelDispatch) is undone.
     */
    void revertToAllocated(String requestId);

    List<RequestSummary> listAllRequests();
    List<RequestSummary> listApprovedRequests();
}
