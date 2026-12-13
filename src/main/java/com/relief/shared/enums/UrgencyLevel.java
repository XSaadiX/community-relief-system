package com.relief.shared.enums;

/**
 * Urgency priority levels used by verification (Member 3) and Urgency-First allocation (Member 4).
 */
public enum UrgencyLevel {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    CRITICAL(4);

    private final int weight;

    UrgencyLevel(int weight) {
        this.weight = weight;
    }

    public int getWeight() {
        return weight;
    }
}
