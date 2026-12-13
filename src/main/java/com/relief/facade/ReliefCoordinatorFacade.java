package com.relief.facade;

import com.relief.auth.DefaultAuthService;
import com.relief.auth.proxy.CoreOperationGateway;
import com.relief.auth.proxy.ProtectedOperationGateway;
import com.relief.auth.proxy.RoleAccessControlProxy;
import com.relief.allocation.DefaultAllocationService;
import com.relief.dispatch.DefaultDispatchService;
import com.relief.inventory.DefaultInventoryService;
import com.relief.notifications.DefaultNotificationReportService;
import com.relief.requests.DefaultRequestService;
import com.relief.shared.contracts.*;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.Role;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * GoF Pattern #2 — Facade (Structural, GoF p. 185)
 * Participant: Facade
 * Owned by Member 1.
 *
 * Provides a single, clean, role-protected entry point for the JavaFX UI over all 6 subsystems:
 * AuthService, InventoryService, RequestService, AllocationService, DispatchService, and NotificationReportService.
 */
public class ReliefCoordinatorFacade {
    private final AuthService authService;
    private final InventoryService inventoryService;
    private final RequestService requestService;
    private final AllocationService allocationService;
    private final DispatchService dispatchService;
    private final NotificationReportService notificationReportService;
    private final RoleAccessControlProxy accessProxy;

    public ReliefCoordinatorFacade() {
        this.notificationReportService = new DefaultNotificationReportService();
        ReliefEventPublisher bus = notificationReportService.getEventPublisher();
        this.authService = new DefaultAuthService(bus);
        this.inventoryService = new DefaultInventoryService(bus);
        this.requestService = new DefaultRequestService(bus);
        this.allocationService = new DefaultAllocationService(bus);
        this.dispatchService = new DefaultDispatchService(bus);
        ProtectedOperationGateway realGateway = new CoreOperationGateway();
        this.accessProxy = new RoleAccessControlProxy(realGateway, authService);
    }

    // --- Accounts, Partners & Volunteers (Module 1) ---
    public UserAccount getCurrentUser() { return authService.getCurrentUser(); }
    public Optional<UserAccount> switchUser(String username) { return authService.loginAs(username); }
    public List<UserAccount> listAccounts() { return authService.listAccounts(); }
    public List<PartnerOrganization> listPartners() { return authService.listPartners(); }
    public List<VolunteerProfile> listVolunteers() { return authService.listVolunteers(); }
    public List<String> getAccessAuditLog() { return accessProxy.getAccessAuditLog(); }

    public UserAccount registerAccount(String username, String fullName, Role role, Set<Permission> permissions) {
        return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "registerAccount",
                () -> authService.registerAccount(username, fullName, role, permissions));
    }

    public PartnerOrganization registerPartner(String id, String name, String email, String format, boolean verified) {
        return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "registerPartner",
                () -> authService.registerPartner(id, name, email, format, verified));
    }

    public VolunteerProfile registerVolunteer(String id, String fullName, String phone, String availability, String zone) {
        return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "registerVolunteer",
                () -> authService.registerVolunteer(id, fullName, phone, availability, zone));
    }

    // --- Donations, Inventory & Aid Kits (Module 2) ---
    public List<InventoryItemSummary> listInventory() { return inventoryService.listAllInventory(); }
    public String renderInventoryTree() { return inventoryService.renderInventoryTree(); }

    public InventoryItemSummary recordDonation(String itemId, String name, String category,
                                               int quantity, LocalDate expDate, String bin) {
        return accessProxy.executeAuthorized(Permission.MANAGE_INVENTORY, "recordDonation",
                () -> inventoryService.recordDonation(itemId, name, category, quantity, expDate, bin));
    }

    public InventoryItemSummary assemblePresetKit(String kitId, String presetType) {
        return accessProxy.executeAuthorized(Permission.MANAGE_INVENTORY, "assemblePresetKit",
                () -> inventoryService.assemblePresetKit(kitId, presetType));
    }

    // --- Assistance Requests & Verification (Module 3) ---
    public List<RequestSummary> listRequests() { return requestService.listAllRequests(); }

    public RequestSummary submitRequest(RequestIntakeDTO dto) {
        return accessProxy.executeAuthorized(Permission.INTAKE_REQUEST, "submitRequest",
                () -> requestService.createAndSubmitRequest(dto));
    }

    public List<RequestSummary> importPartnerBatch(String format, String rawPayload) {
        return accessProxy.executeAuthorized(Permission.INTAKE_REQUEST, "importPartnerBatch",
                () -> requestService.importPartnerBatch(format, rawPayload));
    }

    public RequestSummary approveRequest(String requestId, String note) {
        return accessProxy.executeAuthorized(Permission.REVIEW_REQUEST, "approveRequest",
                () -> requestService.approveRequest(requestId, note));
    }

    public RequestSummary rejectRequest(String requestId, String reason) {
        return accessProxy.executeAuthorized(Permission.REVIEW_REQUEST, "rejectRequest",
                () -> requestService.rejectRequest(requestId, reason));
    }

    // --- Allocation & Reservation Policies (Module 4) ---
    public List<String> getAllocationStrategies() { return allocationService.getAvailableStrategyNames(); }

    public List<AllocationPlan> compareAllocationStrategies() {
        return allocationService.compareAllStrategies(
                requestService.listApprovedRequests(),
                inventoryService.getAvailableStockMap());
    }

    public AllocationPlan commitAllocation(String strategyName) {
        return accessProxy.executeAuthorized(Permission.RUN_ALLOCATION, "commitAllocation", () -> {
            AllocationPlan plan = allocationService.commitAllocation(
                    strategyName, requestService.listApprovedRequests(), inventoryService);
            for (AllocationEntry entry : plan.entries()) {
                if (entry.allocatedQuantity() > 0) {
                    requestService.markAllocated(entry.requestId());
                    dispatchService.createMissionFromAllocation(entry);
                }
                if (entry.shortfall() > 0) {
                    ShortageSeverity sev = entry.shortfall() >= 25 ? ShortageSeverity.CRITICAL
                            : entry.shortfall() >= 10 ? ShortageSeverity.HIGH : ShortageSeverity.LOW;
                    notificationReportService.escalateShortage(new ShortageIncident(
                            "SHRT-" + entry.requestId(), entry.itemOrKitId(), entry.itemOrKitId(), entry.shortfall(), sev));
                }
            }
            return plan;
        });
    }

    public boolean rollbackLastAllocation() {
        return accessProxy.executeAuthorized(Permission.RUN_ALLOCATION, "rollbackLastAllocation",
                () -> allocationService.rollbackLastAllocation(inventoryService));
    }

    // --- Volunteer Dispatch & Delivery (Module 5) ---
    public List<DeliverySummary> listDeliveryMissions() { return dispatchService.listAllMissions(); }
    public List<String> getDispatchAuditLog() { return dispatchService.getAuditLog(); }

    public DeliverySummary assignVolunteer(String missionId, String volunteerId) {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "assignVolunteer",
                () -> dispatchService.assignVolunteer(missionId, volunteerId));
    }

    public DeliverySummary schedulePickup(String missionId, LocalDateTime pickupTime) {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "schedulePickup",
                () -> dispatchService.schedulePickup(missionId, pickupTime));
    }

    public DeliverySummary confirmHandoff(String missionId, String recipientSignature) {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "confirmHandoff", () -> {
            DeliverySummary summary = dispatchService.confirmHandoff(missionId, recipientSignature);
            requestService.markFulfilled(summary.requestId());
            return summary;
        });
    }

    public boolean undoLastDispatchAction() {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "undoLastDispatchAction",
                dispatchService::undoLastCommand);
    }

    // --- Notifications, Shortages & Reports (Module 6) ---
    public ReliefEventPublisher getEventPublisher() { return notificationReportService.getEventPublisher(); }
    public List<String> getPartnerNotifications() { return notificationReportService.getPartnerNotifications(); }
    public List<ReliefEvent> getEventHistory() { return notificationReportService.getEventHistory(); }
    public List<ShortageIncident> getEscalatedShortages() { return notificationReportService.getEscalatedShortages(); }

    public ShortageIncident escalateShortage(ShortageIncident incident) {
        return accessProxy.executeAuthorized(Permission.ESCALATE_SHORTAGE, "escalateShortage",
                () -> notificationReportService.escalateShortage(incident));
    }

    public String getInventoryReport() {
        return notificationReportService.generateInventoryReport(inventoryService.listAllInventory());
    }

    public String getPendingNeedsReport() {
        return notificationReportService.generatePendingNeedsReport(requestService.listAllRequests());
    }

    public String getDeliveryOutcomesReport() {
        return notificationReportService.generateDeliveryOutcomesReport(dispatchService.listAllMissions());
    }

    // Direct service accessors for unit/integration tests and tab-specific extensions
    public AuthService getAuthService() { return authService; }
    public InventoryService getInventoryService() { return inventoryService; }
    public RequestService getRequestService() { return requestService; }
    public AllocationService getAllocationService() { return allocationService; }
    public DispatchService getDispatchService() { return dispatchService; }
    public NotificationReportService getNotificationReportService() { return notificationReportService; }
}
