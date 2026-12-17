package com.relief.allocation.strategy;

import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.RequestSummary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GoF Pattern #7 — Strategy (Behavioral, GoF p. 315)
 * Participant: ConcreteStrategy
 * Owned by Member 4.
 *
 * Requests are grouped by item/kit ID.
 * <ul>
 *   <li>If total demand for an item fits in stock, every request gets 100%.</li>
 *   <li>Otherwise each request gets {@code floor(stock * requested / totalDemand)}; the few leftover units
 *       (always fewer than the number of requests) are then handed out one at a time, round-robin, to requests
 *       that still have a shortfall, most urgent first.</li>
 * </ul>
 * The sum granted for an item can therefore never exceed its stock, and no request is ever shut out just because
 * it was submitted late.
 *
 * Entries are returned most-urgent-first so that, if the Context's shared-leaf guard has to trim a plan
 * (kit + leaf requests competing for the same SupplyItem), the least urgent lines are trimmed first.
 */
public final class FairShareAllocationStrategy implements AllocationStrategy {
    public static final String NAME = "FAIR_SHARE";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public AllocationPlan computePlan(List<RequestSummary> approvedRequests, Map<String, Integer> availableStock) {
        List<RequestSummary> ordered = AllocationPlanSupport.copyOf(approvedRequests).stream()
                .sorted(AllocationPlanSupport.URGENCY_THEN_SUBMISSION)
                .toList();
        Map<String, Integer> stock = AllocationPlanSupport.copyOf(availableStock);

        // Group request positions (not IDs) by item, preserving urgency order inside every group.
        Map<String, List<Integer>> positionsByItem = new LinkedHashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            positionsByItem.computeIfAbsent(ordered.get(i).itemOrKitId(), k -> new ArrayList<>()).add(i);
        }

        int[] granted = new int[ordered.size()];
        positionsByItem.forEach((itemId, positions) ->
                shareOut(ordered, positions, Math.max(0, stock.getOrDefault(itemId, 0)), granted));

        List<AllocationEntry> entries = new ArrayList<>(ordered.size());
        for (int i = 0; i < ordered.size(); i++) {
            entries.add(AllocationPlanSupport.entryFor(ordered.get(i), granted[i]));
        }
        return AllocationPlanSupport.buildPlan(NAME, entries);
    }

    private static void shareOut(List<RequestSummary> ordered, List<Integer> positions, int stock, int[] granted) {
        long totalDemand = 0;
        for (int pos : positions) {
            totalDemand += AllocationPlanSupport.requested(ordered.get(pos));
        }

        if (totalDemand <= stock) {
            for (int pos : positions) {
                granted[pos] = AllocationPlanSupport.requested(ordered.get(pos));
            }
            return;
        }

        // Scarce: proportional floor share first (long math: stock * requested can exceed Integer.MAX_VALUE).
        int handedOut = 0;
        for (int pos : positions) {
            int share = (int) ((long) stock * AllocationPlanSupport.requested(ordered.get(pos)) / totalDemand);
            granted[pos] = share;
            handedOut += share;
        }

        // Round-robin the remainder, one unit per request with a shortfall, in urgency order.
        int leftover = stock - handedOut;
        boolean progressed = true;
        while (leftover > 0 && progressed) {
            progressed = false;
            for (int pos : positions) {
                if (leftover == 0) {
                    break;
                }
                if (granted[pos] < AllocationPlanSupport.requested(ordered.get(pos))) {
                    granted[pos]++;
                    leftover--;
                    progressed = true;
                }
            }
        }
    }
}
