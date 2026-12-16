package com.relief.requests.adapter;

import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;

import java.util.Locale;

/**
 * Package-private helpers shared by the three adapters so every format reports
 * malformed data with the same ValidationException style. Owned by Member 3.
 */
final class ImportParsing {
    private ImportParsing() {}

    static RequestCategory category(String raw, String where) {
        try {
            return RequestCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ValidationException(where + ": unknown category '" + raw + "' (expected FOOD, HYGIENE or SHELTER).");
        }
    }

    static UrgencyLevel urgency(String raw, String where) {
        try {
            return UrgencyLevel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ValidationException(where + ": unknown urgency '" + raw + "' (expected LOW, MEDIUM, HIGH or CRITICAL).");
        }
    }

    static int positiveInt(String raw, String field, String where) {
        try {
            int value = Integer.parseInt(raw.trim());
            if (value <= 0) {
                throw new ValidationException(where + ": " + field + " must be positive but was " + value + ".");
            }
            return value;
        } catch (NumberFormatException | NullPointerException e) {
            throw new ValidationException(where + ": " + field + " is not a valid number: '" + raw + "'.");
        }
    }

    static String required(String raw, String field, String where) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(where + ": " + field + " is required.");
        }
        return raw.trim();
    }
}
