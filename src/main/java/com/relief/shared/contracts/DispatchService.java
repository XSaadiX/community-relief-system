package com.relief.shared.contracts;

import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.DeliverySummary;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Contract for Module 5: Volunteer Dispatch & Delivery (Owned by Member 5).
 * Backed by Command (auditable/undoable dispatch actions) and State (DeliveryMission lifecycle).
 */
public interface DispatchService {
    DeliverySummary createMissionFromAllocation(AllocationEntry allocationEntry);

    DeliverySummary assignVolunteer(String missionId, String volunteerId);
    DeliverySummary schedulePickup(String missionId, LocalDateTime pickupTime);
    DeliverySummary startTransit(String missionId);
    DeliverySummary confirmHandoff(String missionId, String recipientSignature);
    /** IN_TRANSIT -> FAILED_RETRYABLE. Must run through ReportDeliveryFailureCommand (7th ConcreteCommand). */
    DeliverySummary reportDeliveryFailure(String missionId, String reason);
    /**
     * Cancels a mission (CancelDispatchCommand). Do NOT release inventory here — the Facade releases the
     * reserved stock and reverts the request to APPROVED once the mission reaches CANCELLED.
     */
    DeliverySummary cancelMission(String missionId, String reason);
    DeliverySummary retryMission(String missionId, String reason);

    /**
     * Undoes the most recent executed DispatchCommand via the Command Invoker.
     */
    boolean undoLastCommand();

    /**
     * Returns the CURRENT summary of the mission that {@link #undoLastCommand()} would act on next,
     * without changing anything (empty if the undo stack is empty). The Facade uses it to keep the
     * request status and reserved stock consistent when ConfirmHandoff / CancelDispatch are undone.
     */
    Optional<DeliverySummary> peekUndoTarget();

    /**
     * Permanently removes a mission that is still PENDING_ASSIGNMENT (used when the allocation that created it
     * is rolled back). Throws InvalidStateTransitionException for any other state, ValidationException if unknown.
     */
    void discardMission(String missionId);

    List<DeliverySummary> listAllMissions();
    List<String> getAuditLog();
}
