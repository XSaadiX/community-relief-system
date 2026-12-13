package com.relief;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.model.AllocationPlan;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Baseline smoke tests verifying that the shared contracts, starter services,
 * Protection Proxy, Composite inventory, Facade wiring, and Observer bus compile and work together.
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
    void coordinatorCanCompareCommitAndRollbackAllocation() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertEquals("coord_sara", facade.getCurrentUser().getUsername());

        int riceBefore = facade.getInventoryService().getAvailableStockMap().get("ITM-RICE");
        AllocationPlan plan = facade.commitAllocation("FIFO");
        assertTrue(plan.totalAllocated() > 0);

        int riceAfterCommit = facade.getInventoryService().getAvailableStockMap().get("ITM-RICE");
        assertTrue(riceAfterCommit < riceBefore, "Committing Food Kit allocation should decrement leaf SupplyItem stock");

        assertTrue(facade.rollbackLastAllocation(), "Memento rollback should restore previous stock snapshot");
        int riceAfterRollback = facade.getInventoryService().getAvailableStockMap().get("ITM-RICE");
        assertEquals(riceBefore, riceAfterRollback, "Stock must be restored identically after Memento rollback");
    }

    @Test
    void observerBusCapturesSystemEventsAndPartnerNotifications() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertFalse(facade.getEventHistory().isEmpty(), "Seeded startup actions should emit Observer events");
        assertFalse(facade.getPartnerNotifications().isEmpty(), "Partner-scoped events should notify partners");
    }
}
