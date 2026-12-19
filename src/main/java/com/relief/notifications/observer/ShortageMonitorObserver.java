
package com.relief.notifications.observer;

import com.relief.shared.contracts.ReliefEventObserver;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.ReliefEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteObserver:
 * Monitors events related to stock shortages.
 */
public class ShortageMonitorObserver implements ReliefEventObserver {

    private final List<ReliefEvent> shortageEvents = new ArrayList<>();

    @Override
    public void onEvent(ReliefEvent event) {

        if (event.type() == ReliefEventType.STOCK_LOW
                || event.type() == ReliefEventType.SHORTAGE_ESCALATED) {

            shortageEvents.add(event);
        }
    }

    public List<ReliefEvent> getShortageEvents() {
        return Collections.unmodifiableList(shortageEvents);
    }
}
