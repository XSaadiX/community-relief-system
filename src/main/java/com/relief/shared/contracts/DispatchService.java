package com.relief.shared.contracts;

import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.DeliverySummary;

import java.time.LocalDateTime;
import java.util.List;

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
    DeliverySummary reportDeliveryFailure(String missionId, String reason);
    DeliverySummary cancelMission(String missionId, String reason);
    DeliverySummary retryMission(String missionId, String reason);

    /**
     * Undoes the most recent executed DispatchCommand via the Command Invoker.
     */
    boolean undoLastCommand();

    List<DeliverySummary> listAllMissions();
    List<String> getAuditLog();
}
