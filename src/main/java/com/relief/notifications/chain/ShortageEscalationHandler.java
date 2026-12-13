package com.relief.notifications.chain;

import com.relief.shared.model.ShortageIncident;

/**
 * GoF Pattern #12 — Chain of Responsibility (Behavioral, GoF p. 223)
 * Participant: Handler (Abstract Base Class)
 * Owned by Member 6.
 *
 * TODO(Member-6): Implement ConcreteHandlers:
 *  - WarehouseSupervisorHandler (handles LOW severity via local bin rebalance)
 *  - RegionalCoordinatorHandler (handles MEDIUM / HIGH severity via cross-hub transfer & partner notice)
 *  - NetworkDirectorHandler (handles CRITICAL severity via emergency donor appeal)
 */
public abstract class ShortageEscalationHandler {
    private ShortageEscalationHandler nextHandler;

    public ShortageEscalationHandler linkWith(ShortageEscalationHandler next) {
        this.nextHandler = next;
        return next;
    }

    public final void handle(ShortageIncident incident) {
        if (canHandle(incident)) {
            process(incident);
        } else {
            incident.addTrailEntry(getHandlerName() + " escalated [" + incident.getSeverity() + "] to next tier.");
            if (nextHandler != null) {
                nextHandler.handle(incident);
            } else {
                incident.addTrailEntry("UNHANDLED: End of escalation chain reached.");
            }
        }
    }

    protected abstract boolean canHandle(ShortageIncident incident);
    protected abstract void process(ShortageIncident incident);
    protected abstract String getHandlerName();
}
