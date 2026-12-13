package com.relief.shared.enums;

/**
 * Severity levels routed through the Chain of Responsibility shortage escalation pipeline (Member 6).
 */
public enum ShortageSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    /**
     * Single source of truth for classifying a shortfall (in units) into a severity tier.
     * <pre>
     *   1 – 4   -> LOW       (Tier 1: Warehouse Supervisor)
     *   5 – 14  -> MEDIUM    (Tier 2: Regional Coordinator)
     *   15 – 24 -> HIGH      (Tier 2: Regional Coordinator)
     *   25+     -> CRITICAL  (Tier 3: Network Director)
     * </pre>
     */
    public static ShortageSeverity fromDeficit(int deficitUnits) {
        if (deficitUnits >= 25) return CRITICAL;
        if (deficitUnits >= 15) return HIGH;
        if (deficitUnits >= 5) return MEDIUM;
        return LOW;
    }
}
