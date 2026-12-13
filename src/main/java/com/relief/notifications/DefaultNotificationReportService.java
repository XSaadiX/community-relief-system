package com.relief.notifications;

import com.relief.notifications.chain.ShortageEscalationHandler;
import com.relief.notifications.observer.ReliefEventBus;
import com.relief.shared.contracts.NotificationReportService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.ShortageIncident;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Starter implementation for Module 6: Notifications, Exceptions & Reporting (Owned by Member 6).
 * Member 6 will wire concrete Observers (PartnerNotificationObserver, AuditTrailObserver, ShortageMonitorObserver)
 * and the 3-tier ShortageEscalationHandler chain.
 */
public class DefaultNotificationReportService implements NotificationReportService {
    private final ReliefEventBus eventBus = new ReliefEventBus();
    private final List<ReliefEvent> eventHistory = new ArrayList<>();
    private final List<String> partnerNotifications = new ArrayList<>();
    private final List<ShortageIncident> escalatedShortages = new ArrayList<>();
    private ShortageEscalationHandler escalationHead;

    public DefaultNotificationReportService() {
        // Starter observers — Member 6 extracts these into dedicated ConcreteObserver classes
        // (PartnerNotificationObserver, AuditTrailObserver, ShortageMonitorObserver) AND updates
        // getPartnerNotifications() and getEventHistory() below to delegate to those observers!
        eventBus.subscribe(eventHistory::add);
        eventBus.subscribe(event -> {
            if (event.partnerId() != null) {
                partnerNotifications.add("[" + event.partnerId() + "] " + event.type() + ": " + event.message());
            }
        });
    }

    public void setEscalationChain(ShortageEscalationHandler head) {
        this.escalationHead = head;
    }

    @Override
    public ReliefEventPublisher getEventPublisher() {
        return eventBus;
    }

    @Override
    public ShortageIncident escalateShortage(ShortageIncident incident) {
        if (escalationHead != null) {
            escalationHead.handle(incident);
        } else {
            // TODO(Member-6): Wire WarehouseSupervisorHandler -> RegionalCoordinatorHandler -> NetworkDirectorHandler in constructor!
            incident.addTrailEntry("Starter fallback: Escalation chain not yet wired by Member 6.");
        }
        escalatedShortages.add(incident);
        eventBus.publish(ReliefEvent.create(
                ReliefEventType.SHORTAGE_ESCALATED, "NotificationReportService", null,
                "Escalated shortage " + incident.getIncidentId() + " (" + incident.getSeverity() + ") for " + incident.getItemName()));
        return incident;
    }

    @Override
    public List<String> getPartnerNotifications() {
        return Collections.unmodifiableList(partnerNotifications);
    }

    @Override
    public List<ReliefEvent> getEventHistory() {
        return Collections.unmodifiableList(eventHistory);
    }

    @Override
    public List<ShortageIncident> getEscalatedShortages() {
        return Collections.unmodifiableList(escalatedShortages);
    }

    @Override
    public String generateInventoryReport(List<InventoryItemSummary> inventory) {
        // TODO(Member-6): Enhance with expiring-soon warnings, low-stock highlights, and totals by category.
        StringBuilder sb = new StringBuilder("=== INVENTORY STATUS REPORT ===\n");
        for (InventoryItemSummary item : inventory) {
            sb.append(String.format("%-14s | %-28s | %-8s | Qty: %4d | Exp: %s%n",
                    item.id(), item.name(), item.isKit() ? "KIT" : "ITEM",
                    item.availableQuantity(), item.earliestExpirationDate()));
        }
        return sb.toString();
    }

    @Override
    public String generatePendingNeedsReport(List<RequestSummary> requests) {
        StringBuilder sb = new StringBuilder("=== PENDING ASSISTANCE NEEDS REPORT ===\n");
        for (RequestSummary req : requests) {
            sb.append(String.format("%s | Partner: %s | %-8s | %-8s | Qty: %3d | Status: %s%n",
                    req.requestId(), req.partnerId(), req.category(), req.urgency(),
                    req.requestedQuantity(), req.status()));
        }
        return sb.toString();
    }

    @Override
    public String generateDeliveryOutcomesReport(List<DeliverySummary> deliveries) {
        StringBuilder sb = new StringBuilder("=== DELIVERY OUTCOMES REPORT ===\n");
        if (deliveries.isEmpty()) {
            sb.append("No delivery missions dispatched yet.\n");
        }
        for (DeliverySummary d : deliveries) {
            sb.append(String.format("%s | Req: %s | Partner: %s | Vol: %s | Status: %s | Retries: %d%n",
                    d.missionId(), d.requestId(), d.partnerId(),
                    d.assignedVolunteerId() == null ? "UNASSIGNED" : d.assignedVolunteerId(),
                    d.status(), d.retryCount()));
        }
        return sb.toString();
    }
}
