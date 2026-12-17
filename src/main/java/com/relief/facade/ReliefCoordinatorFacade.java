package com.relief.facade;

import com.relief.allocation.DefaultAllocationService;
import com.relief.auth.DefaultAuthService;
import com.relief.auth.proxy.CoreOperationGateway;
import com.relief.auth.proxy.ProtectedOperationGateway;
import com.relief.auth.proxy.RoleAccessControlProxy;
import com.relief.dispatch.DefaultDispatchService;
import com.relief.inventory.DefaultInventoryService;
import com.relief.notifications.DefaultNotificationReportService;
import com.relief.requests.DefaultRequestService;
import com.relief.shared.contracts.*;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.Role;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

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
    private final Deque<CommittedAllocationBatch> committedBatches = new ArrayDeque<>();

    private record CommittedAllocationBatch(List<String> allocatedRequestIds, List<String> createdMissionIds) {}

    public ReliefCoordinatorFacade() {
        this.notificationReportService = new DefaultNotificationReportService();
        ReliefEventPublisher bus = notificationReportService.getEventPublisher();
        this.authService = new DefaultAuthService(bus);
        this.inventoryService = new DefaultInventoryService(bus);
        this.requestService = new DefaultRequestService(bus);
        this.allocationService = new DefaultAllocationService(bus);
        this.dispatchService = new DefaultDispatchService(bus);
        ProtectedOperationGateway realGateway = new CoreOperationGateway();
        this.accessProxy = new RoleAccessControlProxy(realGateway, authService, bus);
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

    public PartnerOrganization setPartnerVerified(String partnerId, boolean verified) {
        return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "setPartnerVerified",
                () -> authService.setPartnerVerified(partnerId, verified));
    }

    public VolunteerProfile registerVolunteer(String id, String fullName, String phone, String availability, String zone) {
        return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "registerVolunteer",
                () -> authService.registerVolunteer(id, fullName, phone, availability, zone));
    }

    public void updateVolunteerAvailability(String volunteerId, boolean available) {
        accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "updateVolunteerAvailability", () -> {
            authService.updateVolunteerAvailability(volunteerId, available);
            return null;
        });
    }  
    public VolunteerProfile updateVolunteerZone(String volunteerId, String assignedZone) {
    return accessProxy.executeAuthorized(Permission.MANAGE_ACCOUNTS, "updateVolunteerZone", () -> {
        if (authService instanceof DefaultAuthService defaultAuth) {
            return defaultAuth.updateVolunteerZone(volunteerId, assignedZone);
        }
        throw new UnsupportedOperationException("Volunteer zone updates require DefaultAuthService.");
    });
}

    // --- Donations, Inventory & Aid Kits (Module 2) ---
    public List<InventoryItemSummary> listInventory() { return inventoryService.listAllInventory(); }
    public String renderInventoryTree() { return inventoryService.renderInventoryTree(); }

    public InventoryItemSummary recordDonation(String itemId, String name, String category,
                                               int quantity, LocalDate expDate, String bin) {
        return accessProxy.executeAuthorized(Permission.RECORD_DONATION, "recordDonation",
                () -> inventoryService.recordDonation(itemId, name, category, quantity, expDate, bin));
    }

    public InventoryItemSummary assemblePresetKit(String kitId, String presetType) {
        return accessProxy.executeAuthorized(Permission.MANAGE_INVENTORY, "assemblePresetKit",
                () -> inventoryService.assemblePresetKit(kitId, presetType));
    }

    public InventoryItemSummary assembleCustomKit(String kitId, String kitName, String category,
                                                  Map<String, Integer> componentQuantities, int minShelfLifeDays) {
        return accessProxy.executeAuthorized(Permission.MANAGE_INVENTORY, "assembleCustomKit",
                () -> inventoryService.assembleCustomKit(kitId, kitName, category, componentQuantities, minShelfLifeDays));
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
    public int getSavedSnapshotCount() { return allocationService.getSavedSnapshotCount(); }

    public List<AllocationPlan> compareAllocationStrategies() {
        return allocationService.compareAllStrategies(
                requestService.listApprovedRequests(),
                inventoryService.getAvailableStockMap(),
                inventoryService);
    }

    public AllocationPlan commitAllocation(String strategyName) {
        return accessProxy.executeAuthorized(Permission.RUN_ALLOCATION, "commitAllocation", () -> {
            AllocationPlan plan = allocationService.commitAllocation(
                    strategyName, requestService.listApprovedRequests(), inventoryService);
            List<String> allocatedRequestIds = new ArrayList<>();
            List<String> createdMissionIds = new ArrayList<>();
            for (AllocationEntry entry : plan.entries()) {
                if (entry.allocatedQuantity() > 0) {
                    requestService.markAllocated(entry.requestId());
                    allocatedRequestIds.add(entry.requestId());
                    DeliverySummary mission = dispatchService.createMissionFromAllocation(entry);
                    createdMissionIds.add(mission.missionId());
                }
                if (entry.shortfall() > 0) {
                    ShortageSeverity sev = ShortageSeverity.fromDeficit(entry.shortfall());
                    notificationReportService.escalateShortage(new ShortageIncident(
                            "SHRT-" + entry.requestId(), entry.itemOrKitId(), entry.itemOrKitId(), entry.shortfall(), sev));
                }
            }
            if (!allocatedRequestIds.isEmpty()) {
                committedBatches.push(new CommittedAllocationBatch(
                        List.copyOf(allocatedRequestIds), List.copyOf(createdMissionIds)));
            }
            return plan;
        });
    }

    public boolean rollbackLastAllocation() {
        return accessProxy.executeAuthorized(Permission.RUN_ALLOCATION, "rollbackLastAllocation", () -> {
            if (committedBatches.isEmpty()) {
                return allocationService.rollbackLastAllocation(inventoryService);
            }
            CommittedAllocationBatch batch = committedBatches.peek();
            // Atomic pre-check: only allow rollback while every mission from this batch is still unstarted.
            // Prevents ghost missions, partial reverts, and double stock release on already-cancelled missions.
            Map<String, DeliverySummary> missionsById = dispatchService.listAllMissions().stream()
                    .collect(Collectors.toMap(DeliverySummary::missionId, m -> m));
            for (String missionId : batch.createdMissionIds()) {
                DeliverySummary mission = missionsById.get(missionId);
                if (mission == null || mission.status() != DeliveryStatus.PENDING_ASSIGNMENT
                        || mission.assignedVolunteerId() != null) {
                    String statusLabel = mission == null ? "MISSING" : mission.status().name();
                    throw new InvalidStateTransitionException(
                            "Cannot roll back last allocation: mission " + missionId
                                    + " is already started/assigned (state=" + statusLabel + ").");
                }
            }
            boolean rolledBack = allocationService.rollbackLastAllocation(inventoryService);
            if (!rolledBack) {
                return false;
            }
            for (String missionId : batch.createdMissionIds()) {
                dispatchService.discardMission(missionId);
            }
            for (String requestId : batch.allocatedRequestIds()) {
                requestService.revertToApproved(requestId);
            }
            committedBatches.pop();
            return true;
        });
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

    public DeliverySummary startTransit(String missionId) {
        return accessProxy.executeAuthorized(Permission.UPDATE_DELIVERY, "startTransit",
                () -> dispatchService.startTransit(missionId));
    }

    public DeliverySummary confirmHandoff(String missionId, String recipientSignature) {
        return accessProxy.executeAuthorized(Permission.UPDATE_DELIVERY, "confirmHandoff", () -> {
            DeliverySummary summary = dispatchService.confirmHandoff(missionId, recipientSignature);
            requestService.markFulfilled(summary.requestId());
            return summary;
        });
    }

    public DeliverySummary reportDeliveryFailure(String missionId, String reason) {
        return accessProxy.executeAuthorized(Permission.UPDATE_DELIVERY, "reportDeliveryFailure",
                () -> dispatchService.reportDeliveryFailure(missionId, reason));
    }

    public DeliverySummary cancelMission(String missionId, String reason) {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "cancelMission", () -> {
            DeliverySummary cancelled = dispatchService.cancelMission(missionId, reason);
            inventoryService.releaseStock(cancelled.itemOrKitId(), cancelled.quantity());
            requestService.revertToApproved(cancelled.requestId());
            return cancelled;
        });
    }

    public DeliverySummary retryMission(String missionId, String reason) {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "retryMission",
                () -> dispatchService.retryMission(missionId, reason));
    }

    public boolean undoLastDispatchAction() {
        return accessProxy.executeAuthorized(Permission.DISPATCH_VOLUNTEER, "undoLastDispatchAction", () -> {
            Optional<DeliverySummary> targetBeforeUndo = dispatchService.peekUndoTarget();
            if (targetBeforeUndo.isPresent() && targetBeforeUndo.get().status() == DeliveryStatus.CANCELLED) {
                DeliverySummary target = targetBeforeUndo.get();
                // Verify request is still APPROVED before reserving stock or resurrecting the cancelled mission
                // (prevents duplicate active missions and double-reserved stock if the request was re-allocated).
                RequestStatus currentReqStatus = findRequestStatus(target.requestId());
                if (currentReqStatus != RequestStatus.APPROVED) {
                    throw new InvalidStateTransitionException(
                            "Cannot undo cancellation of mission " + target.missionId()
                                    + ": request " + target.requestId() + " is currently "
                                    + (currentReqStatus == null ? "MISSING" : currentReqStatus)
                                    + " (must still be APPROVED).");
                }
                inventoryService.reserveStock(target.itemOrKitId(), target.quantity());
                try {
                    boolean undone = dispatchService.undoLastCommand();
                    if (!undone) {
                        inventoryService.releaseStock(target.itemOrKitId(), target.quantity());
                        return false;
                    }
                    requestService.revertToAllocated(target.requestId());
                    return true;
                } catch (RuntimeException ex) {
                    inventoryService.releaseStock(target.itemOrKitId(), target.quantity());
                    throw ex;
                }
            }
            if (targetBeforeUndo.isPresent() && targetBeforeUndo.get().status() == DeliveryStatus.DELIVERED) {
                DeliverySummary target = targetBeforeUndo.get();
                RequestStatus currentReqStatus = findRequestStatus(target.requestId());
                if (currentReqStatus != RequestStatus.FULFILLED) {
                    throw new InvalidStateTransitionException(
                            "Cannot undo handoff of mission " + target.missionId()
                                    + ": request " + target.requestId() + " is currently "
                                    + (currentReqStatus == null ? "MISSING" : currentReqStatus)
                                    + " (must be FULFILLED).");
                }
            }
            boolean undone = dispatchService.undoLastCommand();
            if (undone && targetBeforeUndo.isPresent()
                    && targetBeforeUndo.get().status() == DeliveryStatus.DELIVERED) {
                requestService.revertToAllocated(targetBeforeUndo.get().requestId());
            }
            return undone;
        });
    }

    private RequestStatus findRequestStatus(String requestId) {
        return requestService.listAllRequests().stream()
                .filter(r -> r.requestId().equals(requestId))
                .map(RequestSummary::status)
                .findFirst()
                .orElse(null);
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
        return accessProxy.executeAuthorized(Permission.VIEW_REPORTS, "getInventoryReport",
                () -> notificationReportService.generateInventoryReport(inventoryService.listAllInventory()));
    }

    public String getPendingNeedsReport() {
        return accessProxy.executeAuthorized(Permission.VIEW_REPORTS, "getPendingNeedsReport",
                () -> notificationReportService.generatePendingNeedsReport(requestService.listAllRequests()));
    }

    public String getDeliveryOutcomesReport() {
        return accessProxy.executeAuthorized(Permission.VIEW_REPORTS, "getDeliveryOutcomesReport",
                () -> notificationReportService.generateDeliveryOutcomesReport(dispatchService.listAllMissions()));
    }

    // Direct service accessors for unit/integration tests and tab-specific extensions
    public AuthService getAuthService() { return authService; }
    public InventoryService getInventoryService() { return inventoryService; }
    public RequestService getRequestService() { return requestService; }
    public AllocationService getAllocationService() { return allocationService; }
    public DispatchService getDispatchService() { return dispatchService; }
    public NotificationReportService getNotificationReportService() { return notificationReportService; }
}
