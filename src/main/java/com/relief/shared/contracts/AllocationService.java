package com.relief.shared.contracts;

import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.RequestSummary;

import java.util.List;
import java.util.Map;

/**
 * Contract for Module 4: Allocation & Reservation Policies (Owned by Member 4).
 * Backed by Strategy (FIFO / Urgency-First / Fair-Share) and Memento (checkpoint & rollback).
 */
public interface AllocationService {
    List<String> getAvailableStrategyNames();

    /**
     * Dry-runs a named strategy ("FIFO", "URGENCY_FIRST", "FAIR_SHARE") without mutating real stock.
     */
    AllocationPlan simulateAllocation(String strategyName,
                                      List<RequestSummary> approvedRequests,
                                      Map<String, Integer> availableStock);

    /**
     * Dry-runs a named strategy while resolving AidKits to their underlying leaf SupplyItems via
     * {@code leafDemandResolver}, guaranteeing that combined kit + leaf requests never plan an over-allocation.
     */
    default AllocationPlan simulateAllocation(String strategyName,
                                              List<RequestSummary> approvedRequests,
                                              Map<String, Integer> availableStock,
                                              LeafDemandResolver leafDemandResolver) {
        return simulateAllocation(strategyName, approvedRequests, availableStock);
    }

    /**
     * Dry-runs ALL registered strategies side-by-side so coordinators can compare outcomes.
     */
    List<AllocationPlan> compareAllStrategies(List<RequestSummary> approvedRequests,
                                              Map<String, Integer> availableStock);

    /**
     * Dry-runs ALL registered strategies side-by-side using leaf-stock feasibility checking for AidKits.
     */
    default List<AllocationPlan> compareAllStrategies(List<RequestSummary> approvedRequests,
                                                      Map<String, Integer> availableStock,
                                                      LeafDemandResolver leafDemandResolver) {
        return compareAllStrategies(approvedRequests, availableStock);
    }

    /**
     * Saves a Memento snapshot, reserves stock atomically, and commits the chosen allocation plan.
     */
    AllocationPlan commitAllocation(String strategyName,
                                    List<RequestSummary> approvedRequests,
                                    InventoryService inventoryService);

    /**
     * Restores the most recent Memento snapshot and releases reserved stock back to InventoryService.
     */
    boolean rollbackLastAllocation(InventoryService inventoryService);

    int getSavedSnapshotCount();
    List<AllocationPlan> getCommittedHistory();
}
