
package com.relief.notifications;

import com.relief.notifications.chain.NetworkDirectorHandler;
import com.relief.notifications.chain.RegionalCoordinatorHandler;
import com.relief.notifications.chain.ShortageEscalationHandler;
import com.relief.notifications.chain.WarehouseSupervisorHandler;
import com.relief.notifications.observer.AuditTrailObserver;
import com.relief.notifications.observer.PartnerNotificationObserver;
import com.relief.notifications.observer.ReliefEventBus;
import com.relief.notifications.observer.ShortageMonitorObserver;
import com.relief.shared.contracts.NotificationReportService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.ShortageIncident;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Module 6: Notifications, Exceptions & Reporting.
 * Owned by Member 6.
 *
 * Implements Observer and Chain of Responsibility patterns,
 * together with the three reporting operations.
 */
public class DefaultNotificationReportService implements NotificationReportService {

    private final ReliefEventBus eventBus = new ReliefEventBus();

    private final PartnerNotificationObserver partnerObserver =
            new PartnerNotificationObserver();

    private final AuditTrailObserver auditObserver =
            new AuditTrailObserver();

    private final ShortageMonitorObserver shortageObserver =
            new ShortageMonitorObserver();

    private final List<ShortageIncident> escalatedShortages = new ArrayList<>();

    private ShortageEscalationHandler escalationHead;

    public DefaultNotificationReportService() {

        // Register the three Concrete Observers.
        eventBus.subscribe(partnerObserver);
        eventBus.subscribe(auditObserver);
        eventBus.subscribe(shortageObserver);

        // Build the 3-tier Chain of Responsibility.
        ShortageEscalationHandler tier1 = new WarehouseSupervisorHandler();

        tier1.linkWith(new RegionalCoordinatorHandler())
                .linkWith(new NetworkDirectorHandler());

        this.setEscalationChain(tier1);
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

        if (incident == null) {
            throw new ValidationException("Shortage incident cannot be null.");
        }

        if (escalationHead != null) {
            escalationHead.handle(incident);
        } else {
            incident.addTrailEntry(
                    "Starter fallback: Escalation chain not yet wired by Member 6."
            );
        }

        escalatedShortages.add(incident);

        eventBus.publish(ReliefEvent.create(
                ReliefEventType.SHORTAGE_ESCALATED,
                "NotificationReportService",
                null,
                "Escalated shortage " + incident.getIncidentId()
                        + " (" + incident.getSeverity() + ") for "
                        + incident.getItemName()
        ));

        return incident;
    }

    @Override
    public List<String> getPartnerNotifications() {
        return partnerObserver.getNotifications();
    }

    @Override
    public List<ReliefEvent> getEventHistory() {
        return auditObserver.getEvents();
    }

    public List<ReliefEvent> getShortageEvents() {
        return shortageObserver.getShortageEvents();
    }

    @Override
    public List<ShortageIncident> getEscalatedShortages() {
        return Collections.unmodifiableList(escalatedShortages);
    }

    @Override
    public String generateInventoryReport(List<InventoryItemSummary> inventory) {

        StringBuilder sb = new StringBuilder(
                "=== INVENTORY STATUS REPORT ===\n"
        );

        if (inventory == null || inventory.isEmpty()) {
            return sb.append("No inventory items available.\n").toString();
        }

        int totalItems = 0;
        int totalKits = 0;
        int totalUnits = 0;
        int lowStockCount = 0;
        int expiringSoonCount = 0;
        int expiredCount = 0;

        LocalDate today = LocalDate.now();
        LocalDate next30Days = today.plusDays(30);

        Map<String, Integer> categoryCounts = new TreeMap<>();

        sb.append("\n--- INVENTORY SUMMARY ---\n");

        for (InventoryItemSummary item : inventory) {

            if (item == null) {
                continue;
            }

            // Count items and kits.
            if (item.isKit()) {
                totalKits++;
            } else {
                totalItems++;
            }

            // Calculate total available units.
            totalUnits += item.availableQuantity();

            // Count low-stock items.
            if (item.availableQuantity() < 20) {
                lowStockCount++;
            }

            // Count items by category.
            String category = item.category() == null
                    ? "Uncategorized"
                    : item.category();

            categoryCounts.put(
                    category,
                    categoryCounts.getOrDefault(category, 0) + 1
            );

            // Check expiration dates.
            LocalDate expirationDate = item.earliestExpirationDate();

            if (expirationDate != null) {

                if (expirationDate.isBefore(today)) {
                    expiredCount++;

                } else if (!expirationDate.isAfter(next30Days)) {
                    expiringSoonCount++;
                }
            }
        }

        sb.append("Total Items: ").append(totalItems).append("\n");
        sb.append("Total Kits: ").append(totalKits).append("\n");
        sb.append("Total Available Units: ").append(totalUnits).append("\n");

        sb.append("Low Stock Items (below 20 units): ")
                .append(lowStockCount).append("\n");

        sb.append("Items Expiring Within 30 Days: ")
                .append(expiringSoonCount).append("\n");

        sb.append("Already Expired Items: ")
                .append(expiredCount).append("\n");

        sb.append("\n--- CATEGORY BREAKDOWN ---\n");

        for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
            sb.append(entry.getKey())
                    .append(": ")
                    .append(entry.getValue())
                    .append(" items\n");
        }

        sb.append("\n--- INVENTORY DETAILS ---\n");

        for (InventoryItemSummary item : inventory) {

            if (item == null) {
                continue;
            }

            sb.append(String.format(
                    "%-14s | %-28s | %-8s | Qty: %4d | Category: %-15s | Exp: %s%n",
                    item.id(),
                    item.name(),
                    item.isKit() ? "KIT" : "ITEM",
                    item.availableQuantity(),
                    item.category() == null ? "Uncategorized" : item.category(),
                    item.earliestExpirationDate()
            ));

            if (item.availableQuantity() < 20) {
                sb.append("  WARNING: Low stock!\n");
            }

            LocalDate expirationDate = item.earliestExpirationDate();

            if (expirationDate != null) {

                if (expirationDate.isBefore(today)) {
                    sb.append("  WARNING: This item has expired!\n");

                } else if (!expirationDate.isAfter(next30Days)) {
                    sb.append("  WARNING: This item expires within 30 days!\n");
                }
            }
        }

        return sb.toString();
    }

    @Override
    public String generatePendingNeedsReport(List<RequestSummary> requests) {

        StringBuilder sb = new StringBuilder(
                "=== PENDING ASSISTANCE NEEDS REPORT ===\n"
        );

        if (requests == null || requests.isEmpty()) {
            return sb.append("No assistance requests available.\n").toString();
        }

        int totalRequests = 0;
        int highPriorityCount = 0;
        int criticalPriorityCount = 0;
        int unfulfilledUnits = 0;

        Map<String, Integer> statusCounts = new TreeMap<>();

        sb.append("\n--- REQUEST SUMMARY ---\n");

        for (RequestSummary req : requests) {

            if (req == null) {
                continue;
            }

            totalRequests++;

            // Count requests by status.
            String status = req.status() == null
                    ? "UNKNOWN"
                    : req.status().name();

            statusCounts.put(
                    status,
                    statusCounts.getOrDefault(status, 0) + 1
            );

            // Count high and critical urgency requests.
            if (req.urgency() != null) {

                if (req.urgency() == UrgencyLevel.HIGH) {
                    highPriorityCount++;

                } else if (req.urgency() == UrgencyLevel.CRITICAL) {
                    criticalPriorityCount++;
                }
            }

            // Count requested units for requests not yet fulfilled.
            if (req.status() != RequestStatus.FULFILLED
                    && req.status() != RequestStatus.REJECTED) {

                unfulfilledUnits += req.requestedQuantity();
            }
        }

        sb.append("Total Requests: ").append(totalRequests).append("\n");

        sb.append("High Priority Requests: ")
                .append(highPriorityCount).append("\n");

        sb.append("Critical Priority Requests: ")
                .append(criticalPriorityCount).append("\n");

        sb.append("Total High/Critical Priority Requests: ")
                .append(highPriorityCount + criticalPriorityCount).append("\n");

        sb.append("Requested Units in Non-Fulfilled, Non-Rejected Requests: ")
                .append(unfulfilledUnits).append("\n");

        sb.append("\n--- REQUESTS BY STATUS ---\n");

        for (Map.Entry<String, Integer> entry : statusCounts.entrySet()) {
            sb.append(entry.getKey())
                    .append(": ")
                    .append(entry.getValue())
                    .append(" requests\n");
        }

        sb.append("\n--- REQUEST DETAILS ---\n");

        for (RequestSummary req : requests) {

            if (req == null) {
                continue;
            }

            sb.append(String.format(
                    "%s | Partner: %s | Category: %s | Urgency: %s | Qty: %d | Status: %s%n",
                    req.requestId(),
                    req.partnerId(),
                    req.category(),
                    req.urgency(),
                    req.requestedQuantity(),
                    req.status()
            ));
        }

        sb.append("\nNote: Non-fulfilled requested units are calculated from the original requested quantity. ");
        sb.append("Actual remaining quantities may differ after partial allocation.\n");

        return sb.toString();
    }

    @Override
    public String generateDeliveryOutcomesReport(List<DeliverySummary> deliveries) {

        StringBuilder sb = new StringBuilder(
                "=== DELIVERY OUTCOMES REPORT ===\n"
        );

        if (deliveries == null || deliveries.isEmpty()) {
            return sb.append("No delivery missions dispatched yet.\n").toString();
        }

        int totalDeliveries = 0;
        int deliveredCount = 0;
        int inTransitCount = 0;
        int failedCount = 0;
        int cancelledCount = 0;
        int totalRetries = 0;

        Map<String, Integer> statusCounts = new TreeMap<>();

        for (DeliverySummary d : deliveries) {

            if (d == null) {
                continue;
            }

            totalDeliveries++;

            // Count deliveries by status.
            String status = d.status() == null
                    ? "UNKNOWN"
                    : d.status().name();

            statusCounts.put(
                    status,
                    statusCounts.getOrDefault(status, 0) + 1
            );

            // Count important delivery outcomes.
            if (d.status() == DeliveryStatus.DELIVERED) {
                deliveredCount++;

            } else if (d.status() == DeliveryStatus.IN_TRANSIT) {
                inTransitCount++;

            } else if (d.status() == DeliveryStatus.FAILED_RETRYABLE) {
                failedCount++;

            } else if (d.status() == DeliveryStatus.CANCELLED) {
                cancelledCount++;
            }

            // Calculate total retry attempts.
            totalRetries += d.retryCount();
        }

        double completionRate = totalDeliveries == 0
                ? 0.0
                : (deliveredCount * 100.0) / totalDeliveries;

        sb.append("\n--- DELIVERY SUMMARY ---\n");

        sb.append("Total Delivery Missions: ")
                .append(totalDeliveries).append("\n");

        sb.append("Successfully Delivered: ")
                .append(deliveredCount).append("\n");

        sb.append("Currently In Transit: ")
                .append(inTransitCount).append("\n");

        sb.append("Failed (Retryable): ")
                .append(failedCount).append("\n");

        sb.append("Cancelled: ")
                .append(cancelledCount).append("\n");

        sb.append("Total Retry Attempts: ")
                .append(totalRetries).append("\n");

        sb.append(String.format(
                "Completion Rate: %.2f%%%n",
                completionRate
        ));

        sb.append("\n--- DELIVERIES BY STATUS ---\n");

        for (Map.Entry<String, Integer> entry : statusCounts.entrySet()) {
            sb.append(entry.getKey())
                    .append(": ")
                    .append(entry.getValue())
                    .append(" missions\n");
        }

        sb.append("\n--- DELIVERY DETAILS ---\n");

        for (DeliverySummary d : deliveries) {

            if (d == null) {
                continue;
            }

            sb.append(String.format(
                    "%s | Req: %s | Partner: %s | Volunteer: %s | Qty: %d | Status: %s | Retries: %d%n",
                    d.missionId(),
                    d.requestId(),
                    d.partnerId(),
                    d.assignedVolunteerId() == null
                            ? "UNASSIGNED"
                            : d.assignedVolunteerId(),
                    d.quantity(),
                    d.status(),
                    d.retryCount()
            ));

            if (d.lastAuditNote() != null && !d.lastAuditNote().isBlank()) {
                sb.append("  Audit Note: ")
                        .append(d.lastAuditNote())
                        .append("\n");
            }
        }

        return sb.toString();
    }
}
