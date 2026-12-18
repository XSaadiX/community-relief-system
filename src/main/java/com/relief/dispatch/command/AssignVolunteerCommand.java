package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
public final class AssignVolunteerCommand extends AbstractDispatchCommand {
    private final String volunteerId;
    public AssignVolunteerCommand(DeliveryMission m, String id) { super(m, "volunteer=" + id); volunteerId = id; }
    @Override protected void perform() { mission.getCurrentState().assignVolunteer(mission, volunteerId); }
}
