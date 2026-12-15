
package com.relief.notifications.observer;

import com.relief.shared.contracts.ReliefEventObserver;
import com.relief.shared.model.ReliefEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteObserver:
 * Records all system events for the audit trail.
 */
public class AuditTrailObserver implements ReliefEventObserver {

    private final List<ReliefEvent> events = new ArrayList<>();

    @Override
    public void onEvent(ReliefEvent event) {
        events.add(event);
    }

    public List<ReliefEvent> getEvents() {
        return Collections.unmodifiableList(events);
    }
}
