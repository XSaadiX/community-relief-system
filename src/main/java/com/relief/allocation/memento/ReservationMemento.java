package com.relief.allocation.memento;

import com.relief.shared.model.AllocationPlan;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * GoF Pattern #8 — Memento (Behavioral, GoF p. 283)
 * Participant: Memento
 * Owned by Member 4.
 *
 * Immutable checkpoint of one committed allocation batch: the plan that was committed and the exact quantities
 * that were reserved in inventory for it. The {@link ReservationLedgerOriginator} creates and later consumes it;
 * the {@link ReservationHistoryCaretaker} only stores it and reads {@link #getSnapshotId()} / {@link #getSummary()}.
 */
public final class ReservationMemento {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String snapshotId;
    private final LocalDateTime capturedAt;
    private final AllocationPlan committedPlan;
    private final Map<String, Integer> reservedByItem;

    public ReservationMemento(String snapshotId, AllocationPlan committedPlan, Map<String, Integer> reservedByItem) {
        this.snapshotId = Objects.requireNonNull(snapshotId, "snapshotId");
        this.capturedAt = LocalDateTime.now();
        this.committedPlan = Objects.requireNonNull(committedPlan, "committedPlan");
        this.reservedByItem = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(reservedByItem, "reservedByItem")));
    }

    public String getSnapshotId() { return snapshotId; }
    public LocalDateTime getCapturedAt() { return capturedAt; }
    public AllocationPlan getCommittedPlan() { return committedPlan; }
    public Map<String, Integer> getReservedByItem() { return reservedByItem; }

    /** Total units reserved across all items by this checkpoint. */
    public int getTotalReservedUnits() {
        return reservedByItem.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** One-line, display-safe description. This is all the Caretaker ever needs to know about a Memento. */
    public String getSummary() {
        return snapshotId + " | " + committedPlan.strategyName() + " | " + getTotalReservedUnits()
                + " units across " + reservedByItem.size() + " item(s) | saved " + STAMP.format(capturedAt);
    }

    @Override
    public String toString() {
        return getSummary();
    }
}
