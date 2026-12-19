
package com.relief.notifications;

import com.relief.notifications.observer.ReliefEventBus;
import com.relief.notifications.observer.PartnerNotificationObserver;
import com.relief.notifications.observer.AuditTrailObserver;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.ReliefEvent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import com.relief.notifications.chain.ShortageEscalationHandler;
import com.relief.notifications.chain.WarehouseSupervisorHandler;
import com.relief.notifications.chain.RegionalCoordinatorHandler;
import com.relief.notifications.chain.NetworkDirectorHandler;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.model.ShortageIncident;
import com.relief.notifications.observer.ShortageMonitorObserver;

import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.RequestSummary;

import java.time.LocalDate;
import java.util.List;

class ObserverAndChainTest {

    @Test
    void eventBusNotifiesAllSubscribedObservers() {

        // Arrange
        ReliefEventBus eventBus = new ReliefEventBus();

        PartnerNotificationObserver partnerObserver =
                new PartnerNotificationObserver();

        AuditTrailObserver auditObserver =
                new AuditTrailObserver();

        eventBus.subscribe(partnerObserver);
        eventBus.subscribe(auditObserver);

        ReliefEvent event = ReliefEvent.create(
                ReliefEventType.REQUEST_APPROVED,
                "TestModule",
                "P101",
                "Request approved"
        );

        // Act
        eventBus.publish(event);

        // Assert
        assertEquals(1, partnerObserver.getNotifications().size());
        assertEquals(1, auditObserver.getEvents().size());
    }

@Test
void unsubscribedObserverStopsReceivingEvents() {

    // Arrange
    ReliefEventBus eventBus = new ReliefEventBus();

    PartnerNotificationObserver observer =
            new PartnerNotificationObserver();

    eventBus.subscribe(observer);

    ReliefEvent firstEvent = ReliefEvent.create(
            ReliefEventType.REQUEST_APPROVED,
            "TestModule",
            "P101",
            "First request approved"
    );

    // Act: Receive the first event
    eventBus.publish(firstEvent);

    // Unsubscribe the observer
    eventBus.unsubscribe(observer);

    ReliefEvent secondEvent = ReliefEvent.create(
            ReliefEventType.REQUEST_REJECTED,
            "TestModule",
            "P101",
            "Second request rejected"
    );

    // Publish another event
    eventBus.publish(secondEvent);

    // Assert
    assertEquals(1, observer.getNotifications().size());
}

@Test
void partnerNotificationObserverFiltersEventsWithPartnerId() {

    // Arrange
    PartnerNotificationObserver observer =
            new PartnerNotificationObserver();

    ReliefEvent partnerEvent = ReliefEvent.create(
            ReliefEventType.REQUEST_APPROVED,
            "TestModule",
            "P101",
            "Request approved"
    );

    ReliefEvent systemEvent = ReliefEvent.create(
            ReliefEventType.SHORTAGE_ESCALATED,
            "TestModule",
            null,
            "Shortage escalated"
    );

    // Act
    observer.onEvent(partnerEvent);
    observer.onEvent(systemEvent);

    // Assert
    assertEquals(1, observer.getNotifications().size());

    assertTrue(observer.getNotifications().get(0)
            .contains("P101"));
}

@Test
void lowShortageResolvedAtTier1WarehouseSupervisor() {

    // Arrange
    ShortageEscalationHandler tier1 =
            new WarehouseSupervisorHandler();

    tier1.linkWith(new RegionalCoordinatorHandler())
         .linkWith(new NetworkDirectorHandler());

    ShortageIncident incident = new ShortageIncident(
            "INC-001",
            "ITEM-001",
            "Rice",
            3,
            ShortageSeverity.LOW
    );

    // Act
    tier1.handle(incident);

    // Assert
    assertTrue(incident.isResolved());

    assertEquals(
            "WarehouseSupervisor",
            incident.getHandledBy()
    );

    assertTrue(
            incident.getEscalationTrail().get(0)
                    .contains("WarehouseSupervisor")
    );
}

@Test
void highShortageEscalatesPastTier1AndResolvesAtTier2RegionalCoordinator() {

    // Arrange
    ShortageEscalationHandler tier1 =
            new WarehouseSupervisorHandler();

    tier1.linkWith(new RegionalCoordinatorHandler())
         .linkWith(new NetworkDirectorHandler());

    ShortageIncident incident = new ShortageIncident(
            "INC-002",
            "ITEM-002",
            "Flour",
            18,
            ShortageSeverity.HIGH
    );

    // Act
    tier1.handle(incident);

    // Assert
    assertTrue(incident.isResolved());

    assertEquals(
            "RegionalCoordinator",
            incident.getHandledBy()
    );

    assertTrue(
            incident.getEscalationTrail().stream()
                    .anyMatch(entry -> entry.contains("WarehouseSupervisor")
                            && entry.contains("escalated"))
    );
}

@Test
void criticalShortageTraversesFullChainAndResolvesAtTier3NetworkDirector() {

    // Arrange
    ShortageEscalationHandler tier1 =
            new WarehouseSupervisorHandler();

    tier1.linkWith(new RegionalCoordinatorHandler())
         .linkWith(new NetworkDirectorHandler());

    ShortageIncident incident = new ShortageIncident(
            "INC-003",
            "ITEM-003",
            "Medical Kits",
            30,
            ShortageSeverity.CRITICAL
    );

    // Act
    tier1.handle(incident);

    // Assert
    assertTrue(incident.isResolved());

    assertEquals(
            "NetworkDirector",
            incident.getHandledBy()
    );

    assertEquals(3, incident.getEscalationTrail().size());

    assertTrue(
            incident.getEscalationTrail().get(0)
                    .contains("WarehouseSupervisor")
    );

    assertTrue(
            incident.getEscalationTrail().get(1)
                    .contains("RegionalCoordinator")
    );

    assertTrue(
            incident.getEscalationTrail().get(2)
                    .contains("RESOLVED by NetworkDirector")
    );
}

@Test
void shortageMonitorObserverFiltersShortageEvents() {

    // Arrange
    ShortageMonitorObserver observer =
            new ShortageMonitorObserver();

    ReliefEvent lowStockEvent = ReliefEvent.create(
            ReliefEventType.STOCK_LOW,
            "InventoryModule",
            null,
            "Rice stock is low"
    );

    ReliefEvent escalationEvent = ReliefEvent.create(
            ReliefEventType.SHORTAGE_ESCALATED,
            "NotificationReportService",
            null,
            "Shortage escalated"
    );

    ReliefEvent normalEvent = ReliefEvent.create(
            ReliefEventType.REQUEST_APPROVED,
            "RequestModule",
            "P101",
            "Request approved"
    );

    // Act
    observer.onEvent(lowStockEvent);
    observer.onEvent(escalationEvent);
    observer.onEvent(normalEvent);

    // Assert
    assertEquals(2, observer.getShortageEvents().size());
}

@Test
void inventoryReportCalculatesTotalsAndWarnings() {

    DefaultNotificationReportService service =
            new DefaultNotificationReportService();

    List<InventoryItemSummary> inventory = List.of(
            new InventoryItemSummary(
                    "I001", "Rice", "Food", false,
                    5, LocalDate.now().plusDays(10), "Rice bags"
            ),
            new InventoryItemSummary(
                    "K001", "Medical Kit", "Medical", true,
                    30, LocalDate.now().minusDays(1), "First aid kit"
            )
    );

    String report = service.generateInventoryReport(inventory);

    assertTrue(report.contains("Total Items: 1"));
    assertTrue(report.contains("Total Kits: 1"));
    assertTrue(report.contains("Total Available Units: 35"));
    assertTrue(report.contains("Low Stock Items (below 20 units): 1"));
    assertTrue(report.contains("Items Expiring Within 30 Days: 1"));
    assertTrue(report.contains("Already Expired Items: 1"));
    assertTrue(report.contains("WARNING: Low stock!"));
    assertTrue(report.contains("WARNING: This item has expired!"));
}

@Test
void pendingNeedsReportCalculatesPriorityAndUnfulfilledUnits() {

    DefaultNotificationReportService service =
            new DefaultNotificationReportService();

    List<RequestSummary> requests = List.of(
            new RequestSummary(
                    "R001", "P001", null,
                    UrgencyLevel.HIGH, 5, "I001",
                    10, RequestStatus.SUBMITTED, null, null
            ),
            new RequestSummary(
                    "R002", "P002", null,
                    UrgencyLevel.CRITICAL, 8, "I002",
                    20, RequestStatus.FULFILLED, null, null
            ),
            new RequestSummary(
                    "R003", "P003", null,
                    UrgencyLevel.LOW, 2, "I003",
                    30, RequestStatus.REJECTED, null, null
            )
    );

    String report = service.generatePendingNeedsReport(requests);

    assertTrue(report.contains("Total Requests: 3"));
    assertTrue(report.contains("High Priority Requests: 1"));
    assertTrue(report.contains("Critical Priority Requests: 1"));
    assertTrue(report.contains("Total High/Critical Priority Requests: 2"));
    assertTrue(report.contains(
            "Requested Units in Non-Fulfilled, Non-Rejected Requests: 10"
    ));
    assertTrue(report.contains("SUBMITTED: 1 requests"));
    assertTrue(report.contains("FULFILLED: 1 requests"));
    assertTrue(report.contains("REJECTED: 1 requests"));
}

@Test
void deliveryReportCalculatesCompletionRateAndRetries() {

    DefaultNotificationReportService service =
            new DefaultNotificationReportService();

    List<DeliverySummary> deliveries = List.of(
            new DeliverySummary(
                    "D001", "A001", "R001", "P001",
                    "I001", 10, "V001",
                    DeliveryStatus.DELIVERED,
                    null, 1, "Delivered successfully"
            ),
            new DeliverySummary(
                    "D002", "A002", "R002", "P002",
                    "I002", 20, "V002",
                    DeliveryStatus.IN_TRANSIT,
                    null, 2, "On the way"
            ),
            new DeliverySummary(
                    "D003", "A003", "R003", "P003",
                    "I003", 15, "V003",
                    DeliveryStatus.FAILED_RETRYABLE,
                    null, 3, "Delivery failed"
            ),
            new DeliverySummary(
                    "D004", "A004", "R004", "P004",
                    "I004", 5, null,
                    DeliveryStatus.CANCELLED,
                    null, 4, "Mission cancelled"
            )
    );

    String report = service.generateDeliveryOutcomesReport(deliveries);

    assertTrue(report.contains("Total Delivery Missions: 4"));
    assertTrue(report.contains("Successfully Delivered: 1"));
    assertTrue(report.contains("Currently In Transit: 1"));
    assertTrue(report.contains("Failed (Retryable): 1"));
    assertTrue(report.contains("Cancelled: 1"));
    assertTrue(report.contains("Total Retry Attempts: 10"));
    assertTrue(report.contains("Completion Rate: 25.00%"));
    assertTrue(report.contains("Delivered successfully"));
    assertTrue(report.contains("UNASSIGNED"));
}





}
