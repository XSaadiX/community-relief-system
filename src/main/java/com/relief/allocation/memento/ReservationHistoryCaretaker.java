package com.relief.allocation.memento;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * GoF Pattern #8 — Memento (Behavioral, GoF p. 283)
 * Participant: Caretaker
 * Owned by Member 4.
 *
 * Keeps the checkpoint history (last saved = first restored) without ever reading or changing what is inside a
 * Memento: it only stores, hands back, and asks each Memento for its one-line summary.
 */
public class ReservationHistoryCaretaker {
    private final Deque<ReservationMemento> stack = new ArrayDeque<>();

    public void save(ReservationMemento memento) {
        stack.push(Objects.requireNonNull(memento, "memento"));
    }

    /** Removes and returns the most recent checkpoint, or empty when there is nothing to roll back. */
    public Optional<ReservationMemento> popLatest() {
        return Optional.ofNullable(stack.poll());
    }

    public int size() {
        return stack.size();
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    /** Newest checkpoint first. */
    public List<String> listSnapshotSummaries() {
        return stack.stream().map(ReservationMemento::getSummary).toList();
    }
}
