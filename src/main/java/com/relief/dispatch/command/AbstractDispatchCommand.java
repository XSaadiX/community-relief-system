package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
import com.relief.dispatch.state.DeliveryState;
import java.time.LocalDateTime;
import java.util.Optional;

abstract class AbstractDispatchCommand implements DispatchCommand {
    protected final DeliveryMission mission;
    protected final String detail;
    private final LocalDateTime createdAt = LocalDateTime.now();
    private DeliveryState previousState;
    private String previousVolunteer, previousNote;
    private LocalDateTime previousPickup;
    private int previousRetries;
    private boolean executed;
    AbstractDispatchCommand(DeliveryMission mission, String detail) { this.mission = mission; this.detail = detail; }
    protected abstract void perform();
    @Override public final void execute() {
        previousState = mission.getCurrentState(); previousVolunteer = mission.getAssignedVolunteerId();
        previousPickup = mission.getScheduledPickupTime(); previousNote = mission.getLastAuditNote();
        previousRetries = mission.getRetryCount(); perform(); executed = true;
    }
    @Override public final void undo() {
        if (!executed) throw new IllegalStateException("Cannot undo a command that has not executed");
        mission.setCurrentState(previousState); mission.setAssignedVolunteerId(previousVolunteer);
        mission.setScheduledPickupTime(previousPickup); mission.setRetryCount(previousRetries);
        mission.setLastAuditNote(previousNote); executed = false;
    }
    @Override public LocalDateTime getExecutedAt() { return createdAt; }
    @Override public String getAuditSummary() { return getClass().getSimpleName() + " " + mission.getMissionId() + (detail == null || detail.isBlank() ? "" : " — " + detail); }
    @Override public Optional<DeliveryMission> getTargetMission() { return Optional.of(mission); }
}
