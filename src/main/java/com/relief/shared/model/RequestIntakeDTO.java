package com.relief.shared.model;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.UrgencyLevel;

/**
 * Canonical DTO produced by PartnerRequestImporter adapters (Member 3 — Adapter pattern)
 * and consumed by AssistanceRequestCreator factory methods (Member 3 — Factory Method pattern).
 */
public record RequestIntakeDTO(
        String partnerId,
        RequestCategory category,
        UrgencyLevel urgency,
        int householdCount,
        String itemOrKitId,
        int requestedQuantity,
        String specialNotes,
        String sourceFormat
) {}
