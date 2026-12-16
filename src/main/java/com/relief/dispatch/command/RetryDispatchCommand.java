package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class RetryDispatchCommand extends AbstractDispatchCommand {
    private final String reason;
    public RetryDispatchCommand(DeliveryMission m, String r) { super(m, r); reason = r; }
    @Override protected void perform() { mission.getCurrentState().retry(mission, reason); }
}
