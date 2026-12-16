package com.relief.dispatch.state;
import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
import java.time.LocalDateTime;
public final class AssignedState extends AbstractDeliveryState {
    public AssignedState() { super(DeliveryStatus.ASSIGNED); }
    @Override public void schedulePickup(DeliveryMission m, LocalDateTime t) { m.setScheduledPickupTime(t); transition(m, DeliveryStatus.PICKUP_SCHEDULED, "Pickup scheduled for " + t); }
    @Override public void cancel(DeliveryMission m, String r) { transition(m, DeliveryStatus.CANCELLED, "Cancelled: " + r); }
}
