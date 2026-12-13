package com.relief.allocation.memento;

import com.relief.shared.model.AllocationPlan;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GoF Pattern #8 — Memento (Behavioral, GoF p. 283)
 * Participant: Memento (immutable snapshot of reserved quantities before an allocation batch)
 * Owned by Member 4.
 *
 * TODO(Member-4): Pair with ReservationLedgerOriginator and ReservationHistoryCaretaker
 * to support multi-level checkpointing and atomic rollback of stock reservations.
 */
public final class ReservationMemento {
    private final String snapshotId;
    private final LocalDateTime capturedAt;
    private final AllocationPlan committedPlan;
    private final Map<String, Integer> reservedByItem;

    public ReservationMemento(String snapshotId, AllocationPlan committedPlan, Map<String, Integer> reservedByItem) {
        this.snapshotId = snapshotId;
        this.capturedAt = LocalDateTime.now();
        this.committedPlan = committedPlan;
        this.reservedByItem = Collections.unmodifiableMap(new LinkedHashMap<>(reservedByItem));
    }

    public String getSnapshotId() { return snapshotId; }
    public LocalDateTime getCapturedAt() { return capturedAt; }
    public AllocationPlan getCommittedPlan() { return committedPlan; }
    public Map<String, Integer> getReservedByItem() { return reservedByItem; }
}
