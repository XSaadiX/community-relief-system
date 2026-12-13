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

    RequestSummary approveRequest(String requestId, String reviewerNote);
    RequestSummary rejectRequest(String requestId, String rejectionReason);
    void markAllocated(String requestId);
    void markFulfilled(String requestId);

    List<RequestSummary> listAllRequests();
    List<RequestSummary> listApprovedRequests();
}
