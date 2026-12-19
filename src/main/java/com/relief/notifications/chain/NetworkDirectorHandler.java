
package com.relief.notifications.chain;

import com.relief.shared.model.ShortageIncident;
import com.relief.shared.enums.ShortageSeverity;

public class NetworkDirectorHandler extends ShortageEscalationHandler {

    @Override
    protected boolean canHandle(ShortageIncident incident) {
        return incident.getSeverity() == ShortageSeverity.CRITICAL;
    }

    @Override
    protected void process(ShortageIncident incident) {
        String resolutionNote =
                "Triggered emergency donor outreach appeal & partner reserve mobilization for deficit of "
                + incident.getDeficitQuantity() + " units.";

        incident.markResolved(getHandlerName(), resolutionNote);
    }

    @Override
    protected String getHandlerName() {
        return "NetworkDirector";
    }
}
