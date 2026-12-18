package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class ConfirmHandoffCommand extends AbstractDispatchCommand {
    private final String signature;
    public ConfirmHandoffCommand(DeliveryMission m, String s) { super(m, "recipient=" + s); signature = s; }
    @Override protected void perform() { mission.getCurrentState().confirmHandoff(mission, signature); }
}
