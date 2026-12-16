package com.relief.allocation;

import com.relief.allocation.memento.ReservationHistoryCaretaker;
import com.relief.allocation.memento.ReservationLedgerOriginator;
import com.relief.allocation.memento.ReservationMemento;
import com.relief.allocation.strategy.AllocationPlanSupport;
import com.relief.allocation.strategy.AllocationStrategy;
import com.relief.allocation.strategy.FairShareAllocationStrategy;
import com.relief.allocation.strategy.FifoAllocationStrategy;
import com.relief.allocation.strategy.UrgencyFirstAllocationStrategy;
import com.relief.shared.contracts.AllocationService;
import com.relief.shared.contracts.InventoryService;
import com.relief.shared.contracts.LeafDemandResolver;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Module 4: Allocation & Reservation Policies (Owned by Member 4).
 *
 * <ul>
 *   <li>GoF Pattern #7 — Strategy (p. 315): this class is the <b>Context</b>. It holds the registered
 *       {@link AllocationStrategy} policies (FIFO, URGENCY_FIRST, FAIR_SHARE) and delegates plan computation to
 *       whichever one is named, with no policy-specific branching.</li>
 *   <li>GoF Pattern #8 — Memento (p. 283): commits are checkpointed through a
 *       {@link ReservationLedgerOriginator} (creates/restores mementos) and a
 *       {@link ReservationHistoryCaretaker} (stores them), giving multi-level, exact rollback.</li>
 * </ul>
 *
 * Guarantees: a plan never promises more than the real leaf stock (see {@link #enforceLeafStockFeasibility}), a
 * failed commit leaves inventory untouched, and a rollback releases exactly what the checkpoint reserved.
 */
public class DefaultAllocationService implements AllocationService {
    private final Map<String, AllocationStrategy> strategies = new LinkedHashMap<>();
    private final ReservationLedgerOriginator ledger = new ReservationLedgerOriginator();
    private final ReservationHistoryCaretaker history = new ReservationHistoryCaretaker();
    private final ReliefEventPublisher eventPublisher;
    private int allocSeq = 1;

    public DefaultAllocationService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        // Registration order = display order in Tab 4 (LinkedHashMap).
        registerStrategy(new FifoAllocationStrategy());
        registerStrategy(new UrgencyFirstAllocationStrategy());
        registerStrategy(new FairShareAllocationStrategy());
    }

    public final void registerStrategy(AllocationStrategy strategy) {
        strategies.put(normalize(strategy.getName()), strategy);
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toUpperCase().replace(' ', '_').replace('-', '_');
    }

    private AllocationStrategy requireStrategy(String strategyName) {
        AllocationStrategy strategy = strategies.get(normalize(strategyName));
        if (strategy == null) {
            throw new IllegalArgumentException("Unknown allocation strategy: " + strategyName
                    + ". Available: " + String.join(", ", strategies.keySet()));
        }
        return strategy;
    }

    @Override
    public List<String> getAvailableStrategyNames() {
        return List.copyOf(strategies.keySet());
    }

    // ------------------------------------------------------------------ Strategy: dry runs

    @Override
    public AllocationPlan simulateAllocation(String strategyName,
                                             List<RequestSummary> approvedRequests,
                                             Map<String, Integer> availableStock) {
        return simulateAllocation(strategyName, approvedRequests, availableStock, LeafDemandResolver.identity());
    }

    @Override
    public AllocationPlan simulateAllocation(String strategyName,
                                             List<RequestSummary> approvedRequests,
                                             Map<String, Integer> availableStock,
                                             LeafDemandResolver leafDemandResolver) {
        AllocationStrategy strategy = requireStrategy(strategyName);
        return planWith(strategy, approvedRequests, availableStock, leafDemandResolver);
    }

    @Override
    public List<AllocationPlan> compareAllStrategies(List<RequestSummary> approvedRequests,
                                                     Map<String, Integer> availableStock) {
        return compareAllStrategies(approvedRequests, availableStock, LeafDemandResolver.identity());
    }

    @Override
    public List<AllocationPlan> compareAllStrategies(List<RequestSummary> approvedRequests,
                                                     Map<String, Integer> availableStock,
                                                     LeafDemandResolver leafDemandResolver) {
        return strategies.values().stream()
                .map(s -> planWith(s, approvedRequests, availableStock, leafDemandResolver))
                .toList();
    }

    private AllocationPlan planWith(AllocationStrategy strategy,
                                    List<RequestSummary> approvedRequests,
                                    Map<String, Integer> availableStock,
                                    LeafDemandResolver leafDemandResolver) {
        List<RequestSummary> requests = approvedRequests == null ? List.of()
                : approvedRequests.stream().filter(Objects::nonNull).toList();
        Map<String, Integer> stock = availableStock == null ? Map.of() : availableStock;
        AllocationPlan rawPlan = strategy.computePlan(requests, stock);
        return enforceLeafStockFeasibility(rawPlan, stock,
                leafDemandResolver == null ? LeafDemandResolver.identity() : leafDemandResolver);
    }

    /**
     * Guards any strategy's plan against shared-leaf over-allocation when a batch requests both an AidKit
     * and one or more of its underlying SupplyItems (or two kits sharing leaves).
     * Walks the strategy-ordered entries and caps each grant to what remains in the shared leaf stock pool.
     */
    private AllocationPlan enforceLeafStockFeasibility(AllocationPlan rawPlan,
                                                       Map<String, Integer> availableStock,
                                                       LeafDemandResolver resolver) {
        Map<String, Integer> remainingLeaves = new LinkedHashMap<>(availableStock);
        List<AllocationEntry> feasibleEntries = new ArrayList<>(rawPlan.entries().size());

        for (AllocationEntry entry : rawPlan.entries()) {
            int proposed = Math.max(0, entry.allocatedQuantity());
            int granted = 0;
            if (proposed > 0) {
                Map<String, Integer> unitDemand = resolver.resolveLeafDemand(entry.itemOrKitId(), 1);
                if (!unitDemand.isEmpty()) {
                    int maxFeasible = proposed;
                    for (Map.Entry<String, Integer> leaf : unitDemand.entrySet()) {
                        int perUnit = leaf.getValue();
                        if (perUnit > 0) {
                            int leafAvail = remainingLeaves.getOrDefault(leaf.getKey(), 0);
                            maxFeasible = Math.min(maxFeasible, leafAvail / perUnit);
                        }
                    }
                    granted = Math.max(0, maxFeasible);
                    if (granted > 0) {
                        for (Map.Entry<String, Integer> leaf : unitDemand.entrySet()) {
                            remainingLeaves.merge(leaf.getKey(), -leaf.getValue() * granted, Integer::sum);
                        }
                    }
                }
            }
            feasibleEntries.add(new AllocationEntry(
                    entry.allocationId(), entry.requestId(), entry.partnerId(),
                    entry.itemOrKitId(), entry.requestedQuantity(), granted));
        }
        return AllocationPlanSupport.buildPlan(rawPlan.strategyName(), feasibleEntries);
    }

    // ------------------------------------------------------------------ Memento: commit & rollback

    @Override
    public synchronized AllocationPlan commitAllocation(String strategyName,
                                                        List<RequestSummary> approvedRequests,
                                                        InventoryService inventoryService) {
        Objects.requireNonNull(inventoryService, "inventoryService");
        AllocationStrategy strategy = requireStrategy(strategyName);

        // Plan against real leaf stock (InventoryService doubles as the LeafDemandResolver).
        AllocationPlan plan = planWith(strategy, approvedRequests, inventoryService.getAvailableStockMap(), inventoryService);

        // Reserve atomically: if any line fails, everything reserved so far in this batch is released.
        Map<String, Integer> reserved = new LinkedHashMap<>();
        try {
            for (AllocationEntry entry : plan.entries()) {
                if (entry.allocatedQuantity() > 0) {
                    inventoryService.reserveStock(entry.itemOrKitId(), entry.allocatedQuantity());
                    reserved.merge(entry.itemOrKitId(), entry.allocatedQuantity(), Integer::sum);
                }
            }
        } catch (RuntimeException failure) {
            releaseAfterFailure(inventoryService, reserved, failure);
            throw failure;
        }

        // Nothing reserved => nothing to roll back, so no checkpoint and no allocation IDs are consumed.
        String checkpointNote = "no checkpoint saved";
        if (!reserved.isEmpty()) {
            plan = stampAllocationIds(plan);
            ReservationMemento memento = ledger.createSnapshot(plan, reserved);
            history.save(memento);
            checkpointNote = "checkpoint " + memento.getSnapshotId();
        }
        publish(ReliefEventType.ALLOCATION_COMMITTED, "Committed " + plan.strategyName() + " allocation: "
                + plan.totalAllocated() + "/" + plan.totalRequested() + " units (" + checkpointNote + ")");
        return plan;
    }

    @Override
    public synchronized boolean rollbackLastAllocation(InventoryService inventoryService) {
        Objects.requireNonNull(inventoryService, "inventoryService");
        Optional<ReservationMemento> latest = history.popLatest();
        if (latest.isEmpty()) {
            return false;
        }
        ReservationMemento memento = latest.get();
        Map<String, Integer> toRelease = ledger.restoreFromMemento(memento);
        toRelease.forEach(inventoryService::releaseStock);
        publish(ReliefEventType.ALLOCATION_ROLLED_BACK, "Rolled back " + memento.getSnapshotId()
                + " (" + memento.getCommittedPlan().strategyName() + "): released "
                + memento.getTotalReservedUnits() + " reserved units");
        return true;
    }

    @Override
    public synchronized int getSavedSnapshotCount() {
        return history.size();
    }

    @Override
    public synchronized List<AllocationPlan> getCommittedHistory() {
        return ledger.getCommittedPlans();
    }

    /** Newest checkpoint first; for UI/debug use (not part of the shared contract). */
    public synchronized List<String> getSnapshotSummaries() {
        return history.listSnapshotSummaries();
    }

    // ------------------------------------------------------------------ helpers

    /** Replaces the strategies' provisional dry-run IDs with real sequential allocation IDs (ALC-001, ...). */
    private AllocationPlan stampAllocationIds(AllocationPlan plan) {
        List<AllocationEntry> stamped = new ArrayList<>(plan.entries().size());
        for (AllocationEntry e : plan.entries()) {
            stamped.add(new AllocationEntry(String.format("ALC-%03d", allocSeq++), e.requestId(), e.partnerId(),
                    e.itemOrKitId(), e.requestedQuantity(), e.allocatedQuantity()));
        }
        return AllocationPlanSupport.buildPlan(plan.strategyName(), stamped);
    }

    private static void releaseAfterFailure(InventoryService inventory, Map<String, Integer> reserved,
                                            RuntimeException original) {
        reserved.forEach((item, qty) -> {
            try {
                inventory.releaseStock(item, qty);
            } catch (RuntimeException releaseFailure) {
                original.addSuppressed(releaseFailure);
            }
        });
    }

    private void publish(ReliefEventType type, String message) {
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(type, "AllocationService", null, message));
        }
    }
}
