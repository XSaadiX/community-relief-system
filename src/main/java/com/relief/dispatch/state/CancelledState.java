package com.relief.dispatch.state;
import com.relief.shared.enums.DeliveryStatus;
public final class CancelledState extends AbstractDeliveryState { public CancelledState() { super(DeliveryStatus.CANCELLED); } }
