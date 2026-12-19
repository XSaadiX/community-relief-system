package com.relief.notifications.chain;

import com.relief.shared.model.ShortageIncident;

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
