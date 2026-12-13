package com.relief.shared.contracts;

import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.ShortageIncident;

import java.util.List;

/**
 * Contract for Module 6: Notifications, Exceptions & Reporting (Owned by Member 6).
 * Backed by Observer (ReliefEventBus + concrete observers) and Chain of Responsibility (ShortageEscalationHandler).
 */
public interface NotificationReportService {
    ReliefEventPublisher getEventPublisher();

    /**
     * Routes a shortage incident through the Chain of Responsibility escalation handlers.
     */
    ShortageIncident escalateShortage(ShortageIncident incident);

    List<String> getPartnerNotifications();
    List<ReliefEvent> getEventHistory();
    List<ShortageIncident> getEscalatedShortages();

    String generateInventoryReport(List<InventoryItemSummary> inventory);
    String generatePendingNeedsReport(List<RequestSummary> requests);
    String generateDeliveryOutcomesReport(List<DeliverySummary> deliveries);
}
