package com.relief.allocation.strategy;

import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.RequestSummary;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Shared helpers for the ConcreteStrategies (kept out of the {@link AllocationStrategy} interface so the
 * Strategy participants stay tiny and each policy reads as one idea).
 *
 * Owned by Member 4.
 *
 * Allocation IDs: strategies are pure functions and run on every dry run, so they only stamp
 * <em>provisional</em> IDs ({@code ALC-DRY-<requestId>}). The Context ({@code DefaultAllocationService})
 * replaces them with real sequential IDs ({@code ALC-001}, ...) when a plan is actually committed.
 */
public final class AllocationPlanSupport {
    public static final String PROVISIONAL_ID_PREFIX = "ALC-DRY-";

    /** "REQ-9" < "REQ-10": shorter ids first, then lexicographic. Keeps ties deterministic past REQ-999. */
    private static final Comparator<String> REQUEST_ID_ORDER =
            Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder());

    /** Earliest submitted first; identical timestamps fall back to request id so results never flip between runs. */
    public static final Comparator<RequestSummary> SUBMISSION_ORDER =
            Comparator.comparing(RequestSummary::createdAt, Comparator.nullsLast(Comparator.<java.time.LocalDateTime>naturalOrder()))
                    .thenComparing(RequestSummary::requestId, REQUEST_ID_ORDER);

    /** CRITICAL -> HIGH -> MEDIUM -> LOW, then earliest submitted first. */
    public static final Comparator<RequestSummary> URGENCY_THEN_SUBMISSION =
            Comparator.<RequestSummary>comparingInt(r -> r.urgency() == null ? 0 : r.urgency().getWeight())
                    .reversed()
                    .thenComparing(SUBMISSION_ORDER);

    private AllocationPlanSupport() {
    }

    /** Defensive, null-safe copy so strategies never mutate or trust the caller's collections. */
    static List<RequestSummary> copyOf(Collection<RequestSummary> requests) {
        if (requests == null) {
            return List.of();
        }
        return requests.stream().filter(Objects::nonNull).toList();
    }

    static Map<String, Integer> copyOf(Map<String, Integer> stock) {
        return stock == null ? new HashMap<>() : new HashMap<>(stock);
    }

    static int requested(RequestSummary request) {
        return Math.max(0, request.requestedQuantity());
    }

    public static AllocationEntry entryFor(RequestSummary request, int granted) {
        return new AllocationEntry(
                PROVISIONAL_ID_PREFIX + request.requestId(), request.requestId(), request.partnerId(),
                request.itemOrKitId(), request.requestedQuantity(), granted);
    }

    /** Builds an immutable plan whose totals are always derived from its entries (never hand-counted twice). */
    public static AllocationPlan buildPlan(String strategyName, List<AllocationEntry> entries) {
        int totalRequested = 0;
        int totalAllocated = 0;
        int fullySatisfied = 0;
        int partiallyOrUnfulfilled = 0;
        for (AllocationEntry entry : entries) {
            totalRequested += entry.requestedQuantity();
            totalAllocated += entry.allocatedQuantity();
            if (entry.allocatedQuantity() >= entry.requestedQuantity()) {
                fullySatisfied++;
            } else {
                partiallyOrUnfulfilled++;
            }
        }
        return new AllocationPlan(strategyName, List.copyOf(entries),
                totalRequested, totalAllocated, fullySatisfied, partiallyOrUnfulfilled);
    }

    /**
     * Greedy fill used by FIFO and Urgency-First: walk the requests in priority order and grant
     * {@code min(requested, remainingStock)} to each. The caller's stock map is never modified.
     */
    static AllocationPlan allocateInOrder(String strategyName,
                                          List<RequestSummary> orderedRequests,
                                          Map<String, Integer> availableStock) {
        Map<String, Integer> remaining = copyOf(availableStock);
        List<AllocationEntry> entries = new ArrayList<>(orderedRequests.size());
        for (RequestSummary request : orderedRequests) {
            int stock = Math.max(0, remaining.getOrDefault(request.itemOrKitId(), 0));
            int granted = Math.min(requested(request), stock);
            remaining.put(request.itemOrKitId(), stock - granted);
            entries.add(entryFor(request, granted));
        }
        return buildPlan(strategyName, entries);
    }
}
