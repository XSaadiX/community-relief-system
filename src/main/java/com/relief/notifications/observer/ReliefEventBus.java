package com.relief.notifications.observer;

import com.relief.shared.contracts.ReliefEventObserver;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.model.ReliefEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * GoF Pattern #11 — Observer (Behavioral, GoF p. 293)
 * Participant: ConcreteSubject
 * Owned by Member 6.
 */
public class ReliefEventBus implements ReliefEventPublisher {
    private final List<ReliefEventObserver> observers = new CopyOnWriteArrayList<>();

    @Override
    public void subscribe(ReliefEventObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    @Override
    public void unsubscribe(ReliefEventObserver observer) {
        observers.remove(observer);
    }

    @Override
    public void publish(ReliefEvent event) {
        for (ReliefEventObserver observer : observers) {
            observer.onEvent(event);
        }
    }

    public int getObserverCount() {
        return observers.size();
    }
}
