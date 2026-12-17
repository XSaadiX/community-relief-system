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
import com.relief.dispatch.command.*;
import com.relief.dispatch.state.PendingAssignmentState;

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
    private final DispatchCommandInvoker commandInvoker = new DispatchCommandInvoker();
    private int seq = 1;

    public DefaultDispatchService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public DeliverySummary createMissionFromAllocation(AllocationEntry entry) {
        String id = String.format("MSN-%03d", seq++);
        DeliveryMission mission = new DeliveryMission(
                id, entry.allocationId(), entry.requestId(), entry.partnerId(),
                entry.itemOrKitId(), entry.allocatedQuantity(), new PendingAssignmentState());
        missions.put(id, mission);
        recordAudit("Created mission " + id + " for allocation " + entry.allocationId(), entry.partnerId());
        return mission.toSummary();
    }

    @Override
    public DeliverySummary assignVolunteer(String missionId, String volunteerId) {
        requireText(volunteerId, "volunteerId");
        DeliveryMission m = getOrThrow(missionId);
        execute(new AssignVolunteerCommand(m, volunteerId));
        return m.toSummary();
    }

    @Override
    public DeliverySummary schedulePickup(String missionId, LocalDateTime pickupTime) {
        if (pickupTime == null) throw new ValidationException("pickupTime must not be null.");
        DeliveryMission m = getOrThrow(missionId);
        execute(new SchedulePickupCommand(m, pickupTime));
        return m.toSummary();
    }

    @Override
    public DeliverySummary startTransit(String missionId) {
        DeliveryMission m = getOrThrow(missionId);
        execute(new StartTransitCommand(m));
        return m.toSummary();
    }

    @Override
    public DeliverySummary confirmHandoff(String missionId, String recipientSignature) {
        requireText(recipientSignature, "recipientSignature");
        DeliveryMission m = getOrThrow(missionId);
        execute(new ConfirmHandoffCommand(m, recipientSignature));
        return m.toSummary();
    }

    @Override
    public DeliverySummary reportDeliveryFailure(String missionId, String reason) {
        requireText(reason, "reason");
        DeliveryMission m = getOrThrow(missionId);
        execute(new ReportDeliveryFailureCommand(m, reason));
        return m.toSummary();
    }

    @Override
    public DeliverySummary cancelMission(String missionId, String reason) {
        requireText(reason, "reason");
        DeliveryMission m = getOrThrow(missionId);
        execute(new CancelDispatchCommand(m, reason));
        return m.toSummary();
    }

    @Override
    public DeliverySummary retryMission(String missionId, String reason) {
        requireText(reason, "reason");
        DeliveryMission m = getOrThrow(missionId);
        execute(new RetryDispatchCommand(m, reason));
        return m.toSummary();
    }

    @Override
    public boolean undoLastCommand() {
        Optional<DeliveryMission> target = commandInvoker.peekLastMission();
        boolean undone = commandInvoker.undoLast();
        if (undone) target.ifPresent(m -> publishEvent("Undid last dispatch action for " + m.getMissionId(), m.getPartnerId()));
        return undone;
    }

    @Override
    public Optional<DeliverySummary> peekUndoTarget() {
        return commandInvoker.peekLastMission().map(DeliveryMission::toSummary);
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
        List<String> combined = new ArrayList<>(auditLog);
        combined.addAll(commandInvoker.getAuditLog());
        combined.sort(Comparator.naturalOrder());
        return Collections.unmodifiableList(combined);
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
        publishEvent(note, partnerId);
    }

    private void publishEvent(String note, String partnerId) {
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(ReliefEventType.DISPATCH_UPDATED, "DispatchService", partnerId, note));
        }
    }

    private void execute(DispatchCommand command) {
        commandInvoker.executeCommand(command);
        DeliveryMission m = command.getTargetMission().orElseThrow();
        publishEvent(command.getAuditSummary(), m.getPartnerId());
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(name + " must not be null or blank.");
        }
    }
}
