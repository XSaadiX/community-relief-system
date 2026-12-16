package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class StartTransitCommand extends AbstractDispatchCommand {
    public StartTransitCommand(DeliveryMission m) { super(m, ""); }
    @Override protected void perform() { mission.getCurrentState().startTransit(mission); }
}
