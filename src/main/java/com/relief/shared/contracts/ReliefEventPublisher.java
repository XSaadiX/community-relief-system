package com.relief.shared.contracts;

import com.relief.shared.model.ReliefEvent;

/**
 * GoF Observer participant (Subject interface) — implemented by Member 6's ReliefEventBus.
 */
public interface ReliefEventPublisher {
    void subscribe(ReliefEventObserver observer);
    void unsubscribe(ReliefEventObserver observer);
    void publish(ReliefEvent event);
}
