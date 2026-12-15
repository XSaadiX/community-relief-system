
package com.relief.notifications.chain;

import com.relief.shared.model.ShortageIncident;

public class WarehouseSupervisorHandler extends ShortageEscalationHandler {

    @Override
    protected boolean canHandle(ShortageIncident incident) {
        return incident.getSeverity() == ShortageSeverity.LOW;
               com.relief.shared.enums.ShortageSeverity.LOW;
    }

    @Override
    protected void process(ShortageIncident incident) {
        String resolutionNote =
                "Rebalanced local warehouse bins to cover deficit of "
                + incident.getDeficitQuantity() + " units.";

        incident.markResolved(getHandlerName(), resolutionNote);
    }

    @Override
    protected String getHandlerName() {
        return "WarehouseSupervisor";
    }
}
