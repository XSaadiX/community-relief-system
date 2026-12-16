package com.relief.dispatch.state;
import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
public final class InTransitState extends AbstractDeliveryState {
    public InTransitState() { super(DeliveryStatus.IN_TRANSIT); }
    @Override public void confirmHandoff(DeliveryMission m, String s) { transition(m, DeliveryStatus.DELIVERED, "Handoff confirmed by " + s); }
    @Override public void failDelivery(DeliveryMission m, String r) { transition(m, DeliveryStatus.FAILED_RETRYABLE, "Delivery failed: " + r); }
    @Override public void cancel(DeliveryMission m, String r) { transition(m, DeliveryStatus.CANCELLED, "Cancelled: " + r); }
}
