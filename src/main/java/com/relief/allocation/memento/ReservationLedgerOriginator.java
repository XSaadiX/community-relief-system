package com.relief.allocation.memento;

import com.relief.shared.model.AllocationPlan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * GoF Pattern #8 — Memento (Behavioral, GoF p. 283)
 * Participant: Originator
 * Owned by Member 4.
 *
 * Owns the allocation ledger: which quantities of which items are currently reserved by committed allocations,
 * and which plans produced them. It is the only class that creates and consumes {@link ReservationMemento}s,
 * so the ledger's internal maps are never exposed to the Caretaker or the UI (all getters return copies).
 *
 * Flow:
 * <ol>
 *   <li>{@link #createSnapshot} — a batch was reserved in inventory: record it and hand back a Memento of it.</li>
 *   <li>{@link #restoreFromMemento} — undo that batch in the ledger and report exactly what inventory must release.</li>
 * </ol>
 */
public class ReservationLedgerOriginator {
    private final Map<String, Integer> activeReservationsByItem = new LinkedHashMap<>();
    private final List<AllocationPlan> committedPlans = new ArrayList<>();
    private int snapshotSeq = 1;

    /**
     * Records a successfully reserved batch and returns the immutable Memento that can undo exactly that batch.
     *
     * @param committedPlan the plan that was committed (with its final allocation IDs)
     * @param batchReserved item/kit ID -> units reserved for this batch; must not be empty
     */
    public ReservationMemento createSnapshot(AllocationPlan committedPlan, Map<String, Integer> batchReserved) {
        Objects.requireNonNull(committedPlan, "committedPlan");
        Objects.requireNonNull(batchReserved, "batchReserved");
        if (batchReserved.isEmpty()) {
            throw new IllegalArgumentException("Cannot checkpoint an empty reservation batch.");
        }
        ReservationMemento memento = new ReservationMemento(
                String.format("SNAP-%03d", snapshotSeq++), committedPlan, batchReserved);
        memento.getReservedByItem().forEach((item, qty) -> activeReservationsByItem.merge(item, qty, Integer::sum));
        committedPlans.add(committedPlan);
        return memento;
    }

    /**
     * Restores the ledger to the state it had before {@code memento}'s batch was committed.
     * Nothing is changed unless the whole batch can be reversed.
     *
     * @return the exact item/kit quantities {@code InventoryService} must release
     * @throws IllegalStateException if the ledger does not hold the quantities the memento claims
     *                               (i.e. mementos are being restored out of order)
     */
    public Map<String, Integer> restoreFromMemento(ReservationMemento memento) {
        Objects.requireNonNull(memento, "memento");
        Map<String, Integer> batch = memento.getReservedByItem();
        for (Map.Entry<String, Integer> reserved : batch.entrySet()) {
            int active = activeReservationsByItem.getOrDefault(reserved.getKey(), 0);
            if (active < reserved.getValue()) {
                throw new IllegalStateException("Ledger out of sync restoring " + memento.getSnapshotId()
                        + ": " + reserved.getKey() + " has " + active + " reserved but checkpoint holds "
                        + reserved.getValue() + ".");
            }
        }
        batch.forEach((item, qty) -> {
            int remaining = activeReservationsByItem.get(item) - qty;
            if (remaining == 0) {
                activeReservationsByItem.remove(item);
            } else {
                activeReservationsByItem.put(item, remaining);
            }
        });
        int planIndex = committedPlans.lastIndexOf(memento.getCommittedPlan());
        if (planIndex >= 0) {
            committedPlans.remove(planIndex);
        }
        return batch;
    }

    /** Item/kit ID -> units currently held by committed allocations (read-only copy). */
    public Map<String, Integer> getActiveReservations() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(activeReservationsByItem));
    }

    public int getTotalReservedUnits() {
        return activeReservationsByItem.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Committed plans, oldest first (read-only copy). */
    public List<AllocationPlan> getCommittedPlans() {
        return List.copyOf(committedPlans);
    }
}
