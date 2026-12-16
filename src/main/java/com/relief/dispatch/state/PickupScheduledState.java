package com.relief.dispatch.state;
import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
public final class PickupScheduledState extends AbstractDeliveryState {
    public PickupScheduledState() { super(DeliveryStatus.PICKUP_SCHEDULED); }
    @Override public void startTransit(DeliveryMission m) { transition(m, DeliveryStatus.IN_TRANSIT, "Transit started"); }
    @Override public void cancel(DeliveryMission m, String r) { transition(m, DeliveryStatus.CANCELLED, "Cancelled: " + r); }
}
