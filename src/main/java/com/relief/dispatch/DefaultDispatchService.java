package com.relief.dispatch;

import com.relief.shared.contracts.DispatchService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.ReliefEvent;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Starter implementation for Module 5: Volunteer Dispatch & Delivery (Owned by Member 5).
 * Member 5 will route every action through DispatchCommandInvoker (Command pattern) and 7 ConcreteState classes (State pattern).
 */
public class DefaultDispatchService implements DispatchService {
    private final Map<String, DeliveryMission> missions = new LinkedHashMap<>();
    private final List<String> auditLog = new ArrayList<>();
    private final ReliefEventPublisher eventPublisher;
    private int seq = 1;

    public DefaultDispatchService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public DeliverySummary createMissionFromAllocation(AllocationEntry entry) {
        String id = String.format("MSN-%03d", seq++);
        // TODO(Member-5): Initialize with PendingAssignmentState instead of starterPendingState().
        DeliveryMission mission = new DeliveryMission(
                id, entry.allocationId(), entry.requestId(), entry.partnerId(),
                entry.itemOrKitId(), entry.allocatedQuantity(), DeliveryMission.starterPendingState());
        missions.put(id, mission);
        recordAudit("Created mission " + id + " for allocation " + entry.allocationId(), entry.partnerId());
        return mission.toSummary();
    }

    @Override
    public DeliverySummary assignVolunteer(String missionId, String volunteerId) {
        // TODO(Member-5): Wrap in AssignVolunteerCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().assignVolunteer(m, volunteerId);
        recordAudit("Assigned volunteer " + volunteerId + " to " + missionId, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary schedulePickup(String missionId, LocalDateTime pickupTime) {
        // TODO(Member-5): Wrap in SchedulePickupCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().schedulePickup(m, pickupTime);
        recordAudit("Scheduled pickup for " + missionId + " at " + pickupTime, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary startTransit(String missionId) {
        // TODO(Member-5): Wrap in StartTransitCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().startTransit(m);
        recordAudit("Mission " + missionId + " started transit", m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary confirmHandoff(String missionId, String recipientSignature) {
        // TODO(Member-5): Wrap in ConfirmHandoffCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().confirmHandoff(m, recipientSignature);
        recordAudit("Confirmed handoff for " + missionId + " signed by " + recipientSignature, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary reportDeliveryFailure(String missionId, String reason) {
        // TODO(Member-5): Wrap in ReportDeliveryFailureCommand (7th ConcreteCommand) and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().failDelivery(m, reason);
        recordAudit("Delivery failed for " + missionId + ": " + reason, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary cancelMission(String missionId, String reason) {
        // TODO(Member-5): Wrap in CancelDispatchCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().cancel(m, reason);
        recordAudit("Cancelled mission " + missionId + ": " + reason, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public DeliverySummary retryMission(String missionId, String reason) {
        // TODO(Member-5): Wrap in RetryDispatchCommand and execute via DispatchCommandInvoker.
        DeliveryMission m = getOrThrow(missionId);
        m.getCurrentState().retry(m, reason);
        recordAudit("Retried mission " + missionId + ": " + reason, m.getPartnerId());
        return m.toSummary();
    }

    @Override
    public boolean undoLastCommand() {
        // TODO(Member-5): Delegate to DispatchCommandInvoker.undoLast().
        return false;
    }

    @Override
    public Optional<DeliverySummary> peekUndoTarget() {
        // TODO(Member-5): Return Optional.ofNullable(commandInvoker.peekLastMission()).map(DeliveryMission::toSummary).
        return Optional.empty();
    }

    @Override
    public void discardMission(String missionId) {
        DeliveryMission m = getOrThrow(missionId);
        if (m.getCurrentState().getStatus() != DeliveryStatus.PENDING_ASSIGNMENT
                || m.getAssignedVolunteerId() != null) {
            throw new InvalidStateTransitionException(
                    "Cannot discard mission " + missionId + " in state " + m.getCurrentState().getStatus()
                            + "; only unassigned PENDING_ASSIGNMENT missions can be discarded during allocation rollback.");
        }
        missions.remove(missionId);
        recordAudit("Discarded unstarted mission " + missionId + " due to allocation rollback", m.getPartnerId());
    }

    @Override
    public List<DeliverySummary> listAllMissions() {
        return missions.values().stream().map(DeliveryMission::toSummary).toList();
    }

    @Override
    public List<String> getAuditLog() {
        return Collections.unmodifiableList(auditLog);
    }

    private DeliveryMission getOrThrow(String missionId) {
        DeliveryMission m = missions.get(missionId);
        if (m == null) {
            throw new ValidationException("Unknown delivery mission: " + missionId);
        }
        return m;
    }

    private void recordAudit(String note, String partnerId) {
        String entry = LocalDateTime.now() + " | " + note;
        auditLog.add(entry);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(ReliefEventType.DISPATCH_UPDATED, "DispatchService", partnerId, note));
        }
    }
}
