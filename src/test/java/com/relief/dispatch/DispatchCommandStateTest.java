package com.relief.dispatch;

import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.DeliverySummary;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DispatchCommandStateTest {
    @Test
    void happyPathLifecyclePendingToDelivered() {
        DefaultDispatchService service = service();
        String id = mission(service);

        assertEquals(DeliveryStatus.PENDING_ASSIGNMENT, summary(service, id).status());
        service.assignVolunteer(id, "VOL-1");
        service.schedulePickup(id, LocalDateTime.now().plusHours(2));
        service.startTransit(id);
        DeliverySummary delivered = service.confirmHandoff(id, "Recipient");

        assertEquals(DeliveryStatus.DELIVERED, delivered.status());
    }

    @Test
    void illegalTransitionThrowsInvalidStateTransitionException() {
        DefaultDispatchService service = service();
        String pending = mission(service);
        assertThrows(InvalidStateTransitionException.class, () -> service.confirmHandoff(pending, "Recipient"));

        String delivered = mission(service);
        service.assignVolunteer(delivered, "VOL-1");
        service.schedulePickup(delivered, LocalDateTime.now().plusHours(2));
        service.startTransit(delivered);
        service.confirmHandoff(delivered, "Recipient");
        assertThrows(InvalidStateTransitionException.class, () -> service.cancelMission(delivered, "too late"));
    }

    @Test
    void failedDeliveryCommandTransitionsAndCanBeRetriedAndUndone() {
        DefaultDispatchService service = service();
        String id = mission(service);
        service.assignVolunteer(id, "VOL-1");
        service.schedulePickup(id, LocalDateTime.now().plusHours(2));
        service.startTransit(id);
        assertEquals(DeliveryStatus.FAILED_RETRYABLE, service.reportDeliveryFailure(id, "Road closed").status());
        DeliverySummary retried = service.retryMission(id, "Route cleared");
        assertEquals(DeliveryStatus.ASSIGNED, retried.status());
        assertEquals(1, retried.retryCount());

        assertTrue(service.undoLastCommand());
        assertEquals(DeliveryStatus.FAILED_RETRYABLE, summary(service, id).status());
        assertEquals(0, summary(service, id).retryCount());
    }

    @Test
    void commandInvokerRecordsAuditableLogForEveryAction() {
        DefaultDispatchService service = service();
        String id = mission(service);
        service.assignVolunteer(id, "VOL-1");
        service.schedulePickup(id, LocalDateTime.now().plusHours(2));
        service.startTransit(id);
        service.undoLastCommand();

        List<String> log = service.getAuditLog();
        assertTrue(log.stream().anyMatch(line -> line.contains("AssignVolunteerCommand")));
        assertTrue(log.stream().anyMatch(line -> line.contains("SchedulePickupCommand")));
        assertTrue(log.stream().anyMatch(line -> line.contains("StartTransitCommand")));
        assertTrue(log.stream().anyMatch(line -> line.contains("UNDO: StartTransitCommand")));
    }

    @Test
    void undoRevertsSchedulePickupBackToAssignedState() {
        DefaultDispatchService service = service();
        String id = mission(service);
        service.assignVolunteer(id, "VOL-1");
        service.schedulePickup(id, LocalDateTime.now().plusHours(2));

        assertTrue(service.undoLastCommand());
        DeliverySummary restored = summary(service, id);
        assertEquals(DeliveryStatus.ASSIGNED, restored.status());
        assertNull(restored.scheduledPickupTime());
    }

    @Test
    void undoRevertsRetryAndDecrementsRetryCount() {
        DefaultDispatchService service = service();
        String id = mission(service);
        service.assignVolunteer(id, "VOL-1");
        service.schedulePickup(id, LocalDateTime.now().plusHours(2));
        service.startTransit(id);
        service.reportDeliveryFailure(id, "Vehicle issue");
        service.retryMission(id, "Vehicle replaced");

        assertEquals(1, summary(service, id).retryCount());
        assertTrue(service.undoLastCommand());
        assertEquals(DeliveryStatus.FAILED_RETRYABLE, summary(service, id).status());
        assertEquals(0, summary(service, id).retryCount());
    }

    @Test
    void cancelCommandTransitionsMissionToCancelledAndSupportsUndo() {
        DefaultDispatchService service = service();
        String id = mission(service);
        service.assignVolunteer(id, "VOL-1");
        assertEquals(DeliveryStatus.CANCELLED, service.cancelMission(id, "Request withdrawn").status());

        assertTrue(service.undoLastCommand());
        assertEquals(DeliveryStatus.ASSIGNED, summary(service, id).status());
    }

    private static DefaultDispatchService service() { return new DefaultDispatchService(null); }
    private static String mission(DefaultDispatchService service) {
        return service.createMissionFromAllocation(new AllocationEntry("ALC-1", "REQ-1", "PARTNER-1", "KIT-1", 2, 2)).missionId();
    }
    private static DeliverySummary summary(DefaultDispatchService service, String id) {
        return service.listAllMissions().stream().filter(m -> m.missionId().equals(id)).findFirst().orElseThrow();
    }
}
