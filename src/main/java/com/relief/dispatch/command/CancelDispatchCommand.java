package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class CancelDispatchCommand extends AbstractDispatchCommand {
    private final String reason;
    public CancelDispatchCommand(DeliveryMission m, String r) { super(m, r); reason = r; }
    @Override protected void perform() { mission.getCurrentState().cancel(mission, reason); }
}
