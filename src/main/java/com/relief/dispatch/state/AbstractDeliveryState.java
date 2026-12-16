package com.relief.dispatch.state;

import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import java.time.LocalDateTime;

/** Default-deny base for delivery lifecycle actions. */
public abstract class AbstractDeliveryState implements DeliveryState {
    private final DeliveryStatus status;
    protected AbstractDeliveryState(DeliveryStatus status) { this.status = status; }
    @Override public final DeliveryStatus getStatus() { return status; }
    protected final void illegal(String action) {
        throw new InvalidStateTransitionException("Action " + action + " is not allowed in state " + status);
    }
    @Override public void assignVolunteer(DeliveryMission m, String v) { illegal("assignVolunteer"); }
    @Override public void schedulePickup(DeliveryMission m, LocalDateTime t) { illegal("schedulePickup"); }
    @Override public void startTransit(DeliveryMission m) { illegal("startTransit"); }
    @Override public void confirmHandoff(DeliveryMission m, String s) { illegal("confirmHandoff"); }
    @Override public void failDelivery(DeliveryMission m, String r) { illegal("failDelivery"); }
    @Override public void cancel(DeliveryMission m, String r) { illegal("cancel"); }
    @Override public void retry(DeliveryMission m, String r) { illegal("retry"); }
    protected final void transition(DeliveryMission m, DeliveryStatus next, String note) {
        m.setCurrentState(DeliveryStates.forStatus(next));
        m.setLastAuditNote(note);
    }
}
