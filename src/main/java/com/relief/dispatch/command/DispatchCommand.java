package com.relief.dispatch.command;

import com.relief.dispatch.DeliveryMission;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * GoF Pattern #9 — Command (Behavioral, GoF p. 233)
 * Participant: Command
 * Owned by Member 5.
 *
 * TODO(Member-5): Implement all 7 ConcreteCommands + DispatchCommandInvoker:
 *  - AssignVolunteerCommand
 *  - SchedulePickupCommand
 *  - StartTransitCommand
 *  - ConfirmHandoffCommand
 *  - ReportDeliveryFailureCommand
 *  - CancelDispatchCommand
 *  - RetryDispatchCommand
 */
public interface DispatchCommand {
    void execute();
    void undo();
    String getAuditSummary();
    LocalDateTime getExecutedAt();
    Optional<DeliveryMission> getTargetMission();
}
