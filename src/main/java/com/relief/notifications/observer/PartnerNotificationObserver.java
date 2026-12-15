
package com.relief.notifications.observer;

import com.relief.shared.contracts.ReliefEventObserver;
import com.relief.shared.model.ReliefEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ConcreteObserver:
 * Receives events and stores notifications related to partners.
 */
public class PartnerNotificationObserver implements ReliefEventObserver {

    private final List<String> notifications = new ArrayList<>();

    @Override
    public void onEvent(ReliefEvent event) {

        // Only store events that are related to a partner
        if (event.partnerId() != null) {

            String notification = "[" + event.partnerId() + "] "
                    + event.type() + ": " + event.message();

            notifications.add(notification);
        }
    }

    public List<String> getNotifications() {
        return Collections.unmodifiableList(notifications);
    }
}
