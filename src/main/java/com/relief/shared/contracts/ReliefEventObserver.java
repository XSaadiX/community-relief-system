package com.relief.shared.contracts;

import com.relief.shared.model.ReliefEvent;

/**
 * GoF Observer participant (Observer interface) — owned by Member 6,
 * placed in shared.contracts so any module or UI view can subscribe cleanly.
 */
@FunctionalInterface
public interface ReliefEventObserver {
    void onEvent(ReliefEvent event);
}
