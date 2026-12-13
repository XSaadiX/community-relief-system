package com.relief.shared.model;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;

import java.time.LocalDateTime;

/**
 * Read-only summary view of an AssistanceRequest shared across modules
 * (requests -> allocation -> dispatch -> reports) without coupling to concrete request subclasses.
 */
public record RequestSummary(
        String requestId,
        String partnerId,
        RequestCategory category,
        UrgencyLevel urgency,
        int householdCount,
        String itemOrKitId,
        int requestedQuantity,
        RequestStatus status,
        String reviewReason,
        LocalDateTime createdAt
) {}
