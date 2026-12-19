
package com.relief.notifications.chain;

import com.relief.shared.model.ShortageIncident;
import com.relief.shared.enums.ShortageSeverity;

public class RegionalCoordinatorHandler extends ShortageEscalationHandler {

    @Override
    protected boolean canHandle(ShortageIncident incident) {
        return incident.getSeverity() == ShortageSeverity.MEDIUM
                || incident.getSeverity() == ShortageSeverity.HIGH;
    }

    @Override
    protected void process(ShortageIncident incident) {
        String resolutionNote =
                "Approved cross-warehouse transfer & fair-share reprioritization for "
                + incident.getItemName() + ".";

        incident.markResolved(getHandlerName(), resolutionNote);
    }

    @Override
    protected String getHandlerName() {
        return "RegionalCoordinator";
    }
}
