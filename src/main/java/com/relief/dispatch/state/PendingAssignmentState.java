package com.relief.dispatch.state;
import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
public final class PendingAssignmentState extends AbstractDeliveryState {
    public PendingAssignmentState() { super(DeliveryStatus.PENDING_ASSIGNMENT); }
    @Override public void assignVolunteer(DeliveryMission m, String v) { m.setAssignedVolunteerId(v); transition(m, DeliveryStatus.ASSIGNED, "Assigned volunteer " + v); }
    @Override public void cancel(DeliveryMission m, String r) { transition(m, DeliveryStatus.CANCELLED, "Cancelled: " + r); }
}
