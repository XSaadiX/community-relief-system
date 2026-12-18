package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class ReportDeliveryFailureCommand extends AbstractDispatchCommand {
    private final String reason;
    public ReportDeliveryFailureCommand(DeliveryMission m, String r) { super(m, r); reason = r; }
    @Override protected void perform() { mission.getCurrentState().failDelivery(mission, reason); }
}
