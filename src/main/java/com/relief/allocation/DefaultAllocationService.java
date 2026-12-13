package com.relief.allocation;

import com.relief.allocation.memento.ReservationMemento;
import com.relief.allocation.strategy.AllocationStrategy;
import com.relief.shared.contracts.AllocationService;
import com.relief.shared.contracts.InventoryService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;

import java.util.*;

/**
 * Starter implementation for Module 4: Allocation & Reservation Policies (Owned by Member 4).
 * Member 4 will implement FifoAllocationStrategy, UrgencyFirstAllocationStrategy, FairShareAllocationStrategy,
 * plus ReservationLedgerOriginator and ReservationHistoryCaretaker (Memento).
 */
public class DefaultAllocationService implements AllocationService {
    private final Map<String, AllocationStrategy> strategies = new LinkedHashMap<>();
    private final Deque<ReservationMemento> historyStack = new ArrayDeque<>();
    private final List<AllocationPlan> committedPlans = new ArrayList<>();
    private final ReliefEventPublisher eventPublisher;
    private int allocSeq = 1;

    public DefaultAllocationService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        // Starter FIFO strategy — Member 4 extracts into standalone ConcreteStrategy classes & adds UrgencyFirst + FairShare!
        registerStrategy(new AllocationStrategy() {
            @Override public String getName() { return "FIFO"; }
            @Override
            public AllocationPlan computePlan(List<RequestSummary> approvedRequests, Map<String, Integer> availableStock) {
                Map<String, Integer> working = new LinkedHashMap<>(availableStock);
                List<AllocationEntry> entries = new ArrayList<>();
                int totalReq = 0, totalAlloc = 0, full = 0, partial = 0;
                for (RequestSummary req : approvedRequests) {
                    int stock = working.getOrDefault(req.itemOrKitId(), 0);
                    int granted = Math.min(req.requestedQuantity(), stock);
                    working.put(req.itemOrKitId(), stock - granted);
                    entries.add(new AllocationEntry(
                            String.format("ALC-%03d", allocSeq++), req.requestId(), req.partnerId(),
                            req.itemOrKitId(), req.requestedQuantity(), granted));
                    totalReq += req.requestedQuantity();
                    totalAlloc += granted;
                    if (granted >= req.requestedQuantity()) full++; else partial++;
                }
                return new AllocationPlan(getName(), entries, totalReq, totalAlloc, full, partial);
            }
        });
    }

    public void registerStrategy(AllocationStrategy strategy) {
        strategies.put(strategy.getName().toUpperCase(), strategy);
    }

    @Override
    public List<String> getAvailableStrategyNames() {
        return List.copyOf(strategies.keySet());
    }

    @Override
    public AllocationPlan simulateAllocation(String strategyName,
                                             List<RequestSummary> approvedRequests,
                                             Map<String, Integer> availableStock) {
        AllocationStrategy strategy = strategies.get(strategyName.toUpperCase());
        if (strategy == null) {
            throw new IllegalArgumentException("Unknown allocation strategy: " + strategyName);
        }
        return strategy.computePlan(approvedRequests, availableStock);
    }

    @Override
    public List<AllocationPlan> compareAllStrategies(List<RequestSummary> approvedRequests,
                                                     Map<String, Integer> availableStock) {
        return strategies.values().stream()
                .map(s -> s.computePlan(approvedRequests, availableStock))
                .toList();
    }

    @Override
    public AllocationPlan commitAllocation(String strategyName,
                                           List<RequestSummary> approvedRequests,
                                           InventoryService inventoryService) {
        AllocationPlan plan = simulateAllocation(strategyName, approvedRequests, inventoryService.getAvailableStockMap());
        Map<String, Integer> reserved = new LinkedHashMap<>();
        try {
            for (AllocationEntry entry : plan.entries()) {
                if (entry.allocatedQuantity() > 0) {
                    inventoryService.reserveStock(entry.itemOrKitId(), entry.allocatedQuantity());
                    reserved.merge(entry.itemOrKitId(), entry.allocatedQuantity(), Integer::sum);
                }
            }
        } catch (RuntimeException ex) {
            // Roll back partial reservations on failure to guarantee zero over-allocation
            reserved.forEach(inventoryService::releaseStock);
            throw ex;
        }
        historyStack.push(new ReservationMemento("SNAP-" + (historyStack.size() + 1), plan, reserved));
        committedPlans.add(plan);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ALLOCATION_COMMITTED, "AllocationService", null,
                    "Committed " + strategyName + " allocation: " + plan.totalAllocated() + "/" + plan.totalRequested() + " units"));
        }
        return plan;
    }

    @Override
    public boolean rollbackLastAllocation(InventoryService inventoryService) {
        if (historyStack.isEmpty()) {
            return false;
        }
        ReservationMemento snapshot = historyStack.pop();
        snapshot.getReservedByItem().forEach(inventoryService::releaseStock);
        if (!committedPlans.isEmpty()) {
            committedPlans.remove(committedPlans.size() - 1);
        }
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ALLOCATION_ROLLED_BACK, "AllocationService", null,
                    "Rolled back snapshot " + snapshot.getSnapshotId()));
        }
        return true;
    }

    @Override
    public int getSavedSnapshotCount() {
        return historyStack.size();
    }

    @Override
    public List<AllocationPlan> getCommittedHistory() {
        return List.copyOf(committedPlans);
    }
}
