package com.relief.shared.model;

import com.relief.shared.enums.DeliveryStatus;

import java.time.LocalDateTime;

/**
 * Summary snapshot of a DeliveryMission shared between Dispatch (Member 5), Facade (Member 1), and Reports (Member 6).
 */
public record DeliverySummary(
        String missionId,
        String allocationId,
        String requestId,
        String partnerId,
        String itemOrKitId,
        int quantity,
        String assignedVolunteerId,
        DeliveryStatus status,
        LocalDateTime scheduledPickupTime,
        int retryCount,
        String lastAuditNote
) {}
