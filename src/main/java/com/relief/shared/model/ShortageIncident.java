package com.relief.shared.model;

import com.relief.shared.enums.ShortageSeverity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a supply shortage or delivery exception escalated via Member 6's Chain of Responsibility.
 */
public final class ShortageIncident {
    private final String incidentId;
    private final String itemOrKitId;
    private final String itemName;
    private final int deficitQuantity;
    private final ShortageSeverity severity;
    private final LocalDateTime reportedAt;
    private boolean resolved;
    private String handledBy;
    private final List<String> escalationTrail = new ArrayList<>();

    public ShortageIncident(String incidentId, String itemOrKitId, String itemName,
                            int deficitQuantity, ShortageSeverity severity) {
        this.incidentId = incidentId;
        this.itemOrKitId = itemOrKitId;
        this.itemName = itemName;
        this.deficitQuantity = deficitQuantity;
        this.severity = severity;
        this.reportedAt = LocalDateTime.now();
    }

    public String getIncidentId() { return incidentId; }
    public String getItemOrKitId() { return itemOrKitId; }
    public String getItemName() { return itemName; }
    public int getDeficitQuantity() { return deficitQuantity; }
    public ShortageSeverity getSeverity() { return severity; }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public boolean isResolved() { return resolved; }
    public String getHandledBy() { return handledBy; }
    public List<String> getEscalationTrail() { return Collections.unmodifiableList(escalationTrail); }

    public void addTrailEntry(String note) {
        escalationTrail.add(note);
    }

    public void markResolved(String handlerName, String resolutionNote) {
        this.resolved = true;
        this.handledBy = handlerName;
        escalationTrail.add("RESOLVED by " + handlerName + ": " + resolutionNote);
    }
}
