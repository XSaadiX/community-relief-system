package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
import java.time.LocalDateTime;
public final class SchedulePickupCommand extends AbstractDispatchCommand {
    private final LocalDateTime pickupTime;
    public SchedulePickupCommand(DeliveryMission m, LocalDateTime t) { super(m, "pickup=" + t); pickupTime = t; }
    @Override protected void perform() { mission.getCurrentState().schedulePickup(mission, pickupTime); }
}
