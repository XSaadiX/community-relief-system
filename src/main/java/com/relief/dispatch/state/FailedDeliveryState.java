package com.relief.dispatch.state;
import com.relief.dispatch.DeliveryMission;
import com.relief.shared.enums.DeliveryStatus;
public final class FailedDeliveryState extends AbstractDeliveryState {
    public FailedDeliveryState() { super(DeliveryStatus.FAILED_RETRYABLE); }
    @Override public void retry(DeliveryMission m, String r) { m.incrementRetryCount(); m.setScheduledPickupTime(null); transition(m, DeliveryStatus.ASSIGNED, "Retry #" + m.getRetryCount() + ": " + r); }
    @Override public void cancel(DeliveryMission m, String r) { transition(m, DeliveryStatus.CANCELLED, "Cancelled: " + r); }
}
