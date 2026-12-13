package com.relief.shared.model;

import java.time.LocalDate;

/**
 * Read-only inventory item/kit summary exposed by Member 2's InventoryService to other modules.
 */
public record InventoryItemSummary(
        String id,
        String name,
        String category,
        boolean isKit,
        int availableQuantity,
        LocalDate earliestExpirationDate,
        String description
) {}
