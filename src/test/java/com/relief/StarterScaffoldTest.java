package com.relief;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.inventory.composite.AidKit;
import com.relief.inventory.composite.SupplyItem;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.Role;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.OverAllocationException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.ShortageIncident;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Baseline smoke & regression tests verifying shared contracts, starter services,
 * Protection Proxy, Composite inventory, Facade wiring, allocation rollback, and Observer bus.
 */
class StarterScaffoldTest {

    @Test
    void protectionProxyBlocksUnauthorizedVolunteerFromInventoryChanges() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertTrue(facade.switchUser("vol_karim").isPresent());

        assertThrows(AccessDeniedException.class, () ->
                facade.recordDonation("ITM-TEST", "Test Item", "FOOD", 10, LocalDate.now().plusMonths(6), "Z-01"));
    }

    @Test
    void coordinatorCanCompareCommitAndRollbackAllocationWithoutGhostMissionsOrStuckRequests() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertEquals("coord_sara", facade.getCurrentUser().getUsername());

        int riceBefore = facade.getInventoryService().getAvailableStockMap().get("ITM-RICE");
        int approvedBefore = facade.getRequestService().listApprovedRequests().size();
        assertEquals(3, approvedBefore);

        AllocationPlan plan = facade.commitAllocation("FIFO");
        assertTrue(plan.totalAllocated() > 0);
        assertEquals(1, facade.getSavedSnapshotCount());
        assertEquals(3, facade.listDeliveryMissions().size());
        assertEquals(0, facade.getRequestService().listApprovedRequests().size());

        int riceAfterCommit = facade.getInventoryService().getAvailableStockMap().get("ITM-RICE");
        assertTrue(riceAfterCommit < riceBefore, "Committing Food Kit allocation should decrement leaf SupplyItem stock");

        assertTrue(facade.rollbackLastAllocation(), "Memento rollback should restore previous stock snapshot");
        assertEquals(0, facade.getSavedSnapshotCount());
        assertEquals(riceBefore, facade.getInventoryService().getAvailableStockMap().get("ITM-RICE"),
                "Stock must be restored identically after Memento rollback");
        assertTrue(facade.listDeliveryMissions().isEmpty(),
                "Rollback must discard unstarted delivery missions created by that allocation batch");
        assertEquals(approvedBefore, facade.getRequestService().listApprovedRequests().size(),
                "Rollback must revert allocated requests back to APPROVED");
    }

    @Test
    void observerBusCapturesSystemEventsAndPartnerNotifications() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertFalse(facade.getEventHistory().isEmpty(), "Seeded startup actions should emit Observer events");
        assertFalse(facade.getPartnerNotifications().isEmpty(), "Partner-scoped events should notify partners");
    }

    @Test
    void combinedKitAndLeafAllocationDoesNotOverAllocateSharedLeaf() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        // Seeded rice = 120, KIT-FOOD-FAM uses 2 rice/kit (REQ-001 asks 20 kits = 40 rice -> 80 rice left).
        // Add a direct request for 100 ITM-RICE: total demand = 140 rice > 120 available.
        RequestSummary riceReq = facade.submitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.HIGH, 50, "ITM-RICE", 100, "Bulk rice", "MANUAL"));
        facade.approveRequest(riceReq.requestId(), "Approved");

        List<AllocationPlan> dryRuns = facade.compareAllocationStrategies();
        assertFalse(dryRuns.isEmpty());
        AllocationPlan dryFifo = dryRuns.stream()
                .filter(p -> "FIFO".equalsIgnoreCase(p.strategyName()))
                .findFirst().orElseThrow();
        int plannedRice = dryFifo.entries().stream()
                .filter(e -> e.requestId().equals(riceReq.requestId()))
                .findFirst().orElseThrow().allocatedQuantity();
        assertEquals(80, plannedRice, "Dry run must cap leaf request to remaining rice after kit demand");

        // Committing must succeed without throwing OverAllocationException
        AllocationPlan committed = facade.commitAllocation("FIFO");
        assertEquals(0, facade.getInventoryService().getAvailableStockMap().get("ITM-RICE"));
        int committedRice = committed.entries().stream()
                .filter(e -> e.requestId().equals(riceReq.requestId()))
                .findFirst().orElseThrow().allocatedQuantity();
        assertEquals(80, committedRice);
    }

    @Test
    void nestedKitWithSharedLeafComputesAccurateAvailabilityAndReservesAtomically() {
        SupplyItem blanket = new SupplyItem("ITM-B", "Blanket", "SHELTER", 10, LocalDate.now().plusYears(2), "C-01");
        SupplyItem tarp = new SupplyItem("ITM-T", "Tarp", "SHELTER", 10, LocalDate.now().plusYears(2), "C-02");
        AidKit subKit = new AidKit("KIT-SUB", "Sub Kit", "SHELTER", 90, 2);
        subKit.addComponent(blanket, 2);
        subKit.addComponent(tarp, 1);

        AidKit megaKit = new AidKit("KIT-MEGA", "Mega Kit", "SHELTER", 90, 4);
        megaKit.addComponent(subKit, 1);
        megaKit.addComponent(blanket, 1); // Total blanket demand per mega kit = 2 + 1 = 3

        assertEquals(3, megaKit.getAvailableQuantity(), "10 blankets / 3 per mega kit = 3 kits max");
        assertEquals(4, megaKit.getTargetHouseholdSize());
        assertThrows(ValidationException.class, () -> subKit.addComponent(megaKit, 1), "Cycle must be rejected");

        // Atomic reserve failure on DefaultInventoryService leaves zero partial deduction
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        facade.assemblePresetKit("KIT-WINTER", "WINTER_SHELTER");
        facade.assembleCustomKit("KIT-OVERLAP", "Overlap Bundle", "SHELTER",
                Map.of("KIT-WINTER", 1, "ITM-BLANKET", 1), 90);
        // ITM-BLANKET = 65, KIT-OVERLAP uses 3 blankets + 1 tarp -> max 21 kits
        int blanketsBefore = facade.getInventoryService().getAvailableStockMap().get("ITM-BLANKET");
        int tarpsBefore = facade.getInventoryService().getAvailableStockMap().get("ITM-TARP");
        assertEquals(21, facade.getInventoryService().getAvailableStockMap().get("KIT-OVERLAP"));

        assertThrows(OverAllocationException.class, () ->
                facade.getInventoryService().reserveStock("KIT-OVERLAP", 22));
        assertEquals(blanketsBefore, facade.getInventoryService().getAvailableStockMap().get("ITM-BLANKET"),
                "Failed reservation must not partially deduct blankets");
        assertEquals(tarpsBefore, facade.getInventoryService().getAvailableStockMap().get("ITM-TARP"),
                "Failed reservation must not partially deduct tarps");
    }

    @Test
    void recordDonationKeepsEarliestExpirationAndProtectsExistingAidKits() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        LocalDate sooner = LocalDate.now().plusDays(5);

        InventoryItemSummary updated = facade.recordDonation(
                "ITM-RICE", "Fortified Rice Pack (5kg)", "FOOD", 10, sooner, "A-09");
        assertEquals(130, updated.availableQuantity());
        assertEquals(sooner, updated.earliestExpirationDate(),
                "Adding an earlier-expiring batch must update earliestExpirationDate");

        assertThrows(ValidationException.class, () ->
                facade.recordDonation("KIT-FOOD-FAM", "Fake Rice", "FOOD", 5, sooner, "A-01"),
                "Donating with an existing AidKit ID must not overwrite the kit");
    }

    @Test
    void fullHouseholdBundlePresetWorksOutOfTheBoxOnStartup() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        InventoryItemSummary bundle = facade.assemblePresetKit("KIT-FULL-HOUSEHOLD", "FULL_HOUSEHOLD_BUNDLE");
        assertTrue(bundle.isKit());
        assertTrue(bundle.availableQuantity() > 0);
    }

    @Test
    void requestApproveAndRejectEnforceSubmittedStatusGuard() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        RequestSummary req = facade.submitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.LOW, 5, "ITM-RICE", 5, "Test", "MANUAL"));
        facade.rejectRequest(req.requestId(), "Incomplete documentation");

        assertThrows(InvalidStateTransitionException.class, () ->
                facade.approveRequest(req.requestId(), "Late approval"),
                "Cannot approve a REJECTED request");

        // REQ-001 is already APPROVED on startup -> rejecting it must fail
        assertThrows(InvalidStateTransitionException.class, () ->
                facade.rejectRequest("REQ-001", "Too late"),
                "Cannot reject an already APPROVED request");
    }

    @Test
    void cancelMissionReleasesStockAndRevertsRequestToApproved() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        int blanketsBefore = facade.getInventoryService().getAvailableStockMap().get("ITM-BLANKET");
        facade.commitAllocation("FIFO");

        DeliverySummary blanketMission = facade.listDeliveryMissions().stream()
                .filter(m -> m.itemOrKitId().equals("ITM-BLANKET"))
                .findFirst().orElseThrow();
        assertEquals(blanketsBefore - blanketMission.quantity(),
                facade.getInventoryService().getAvailableStockMap().get("ITM-BLANKET"));

        facade.cancelMission(blanketMission.missionId(), "Road closure");
        assertEquals(blanketsBefore, facade.getInventoryService().getAvailableStockMap().get("ITM-BLANKET"),
                "Cancelling a mission must release its reserved stock");

        RequestSummary req = facade.listRequests().stream()
                .filter(r -> r.requestId().equals(blanketMission.requestId()))
                .findFirst().orElseThrow();
        assertEquals(RequestStatus.APPROVED, req.status(),
                "Cancelling a mission must revert its request back to APPROVED");
    }

    @Test
    void shortageSeverityIncludesMediumTierAutomatically() {
        assertEquals(ShortageSeverity.LOW, ShortageSeverity.fromDeficit(4));
        assertEquals(ShortageSeverity.MEDIUM, ShortageSeverity.fromDeficit(5));
        assertEquals(ShortageSeverity.MEDIUM, ShortageSeverity.fromDeficit(14));
        assertEquals(ShortageSeverity.HIGH, ShortageSeverity.fromDeficit(15));
        assertEquals(ShortageSeverity.CRITICAL, ShortageSeverity.fromDeficit(25));

        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        // ITM-TARP has 40 units; request 50 -> deficit = 10 -> MEDIUM
        RequestSummary tarpReq = facade.submitRequest(new RequestIntakeDTO(
                "PART-02", RequestCategory.SHELTER, UrgencyLevel.HIGH, 25, "ITM-TARP", 50, "Roofing", "MANUAL"));
        facade.approveRequest(tarpReq.requestId(), "Approved");
        facade.commitAllocation("FIFO");

        ShortageIncident incident = facade.getEscalatedShortages().stream()
                .filter(s -> s.getItemOrKitId().equals("ITM-TARP"))
                .findFirst().orElseThrow();
        assertEquals(ShortageSeverity.MEDIUM, incident.getSeverity());
    }

    @Test
    void roleSeparationAndViewReportsPermissionEnforcedByProxy() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

        // Account without VIEW_REPORTS is blocked from all 3 reports
        facade.registerAccount("limited_intake", "Limited Intake", Role.DONOR, EnumSet.of(Permission.INTAKE_REQUEST));
        assertTrue(facade.switchUser("limited_intake").isPresent());
        assertThrows(AccessDeniedException.class, facade::getInventoryReport);
        assertThrows(AccessDeniedException.class, facade::getPendingNeedsReport);
        assertThrows(AccessDeniedException.class, facade::getDeliveryOutcomesReport);

        // DONOR can record donations, but cannot assemble kits or dispatch
        assertTrue(facade.switchUser("donor_nadia").isPresent());
        assertDoesNotThrow(() -> facade.recordDonation(
                "ITM-RICE", "Fortified Rice Pack (5kg)", "FOOD", 5, LocalDate.now().plusMonths(12), "A-01"));
        assertThrows(AccessDeniedException.class, () -> facade.assemblePresetKit("KIT-X", "WINTER_SHELTER"));
        assertThrows(AccessDeniedException.class, () -> facade.assignVolunteer("MSN-001", "VOL-01"));

        // VOLUNTEER cannot assign, cancel, retry, or undo dispatch actions
        assertTrue(facade.switchUser("vol_karim").isPresent());
        assertThrows(AccessDeniedException.class, () -> facade.assignVolunteer("MSN-001", "VOL-01"));
        assertThrows(AccessDeniedException.class, () -> facade.cancelMission("MSN-001", "Test"));
        assertThrows(AccessDeniedException.class, facade::undoLastDispatchAction);

        // COORDINATOR can verify partners and toggle volunteer availability
        assertTrue(facade.switchUser("coord_sara").isPresent());
        PartnerOrganization updated = facade.setPartnerVerified("PART-01", false);
        assertFalse(updated.verified());
        facade.updateVolunteerAvailability("VOL-01", false);
        assertFalse(facade.listVolunteers().stream()
                .filter(v -> v.getId().equals("VOL-01")).findFirst().orElseThrow().isAvailable());
    }

    @Test
    void rollbackRejectedIfBatchMissionWasAlreadyAssignedOrCancelled() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        facade.commitAllocation("FIFO");
        DeliverySummary firstMission = facade.listDeliveryMissions().get(0);

        facade.assignVolunteer(firstMission.missionId(), "VOL-01");
        assertThrows(InvalidStateTransitionException.class, facade::rollbackLastAllocation,
                "Cannot roll back an allocation whose mission already has a volunteer assigned");
    }

    @Test
    void emptyCommitDoesNotCreateNoOpMementoSnapshot() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        facade.commitAllocation("FIFO");
        assertEquals(1, facade.getSavedSnapshotCount());

        // Second commit with 0 approved requests left must NOT inflate snapshot count
        AllocationPlan emptyPlan = facade.commitAllocation("FIFO");
        assertEquals(0, emptyPlan.totalAllocated());
        assertEquals(1, facade.getSavedSnapshotCount());
    }
}
