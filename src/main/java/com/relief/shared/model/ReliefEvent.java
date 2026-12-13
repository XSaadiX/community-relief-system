package com.relief.shared.model;

import com.relief.shared.enums.ReliefEventType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Immutable event object broadcast through ReliefEventBus (Member 6 — Observer pattern).
 */
public record ReliefEvent(
        String eventId,
        ReliefEventType type,
        String sourceModule,
        String partnerId,
        String message,
        LocalDateTime timestamp
) {
    public static ReliefEvent create(ReliefEventType type, String sourceModule, String partnerId, String message) {
        return new ReliefEvent(
                "EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                type,
                sourceModule,
                partnerId,
                message,
                LocalDateTime.now()
        );
    }
}
