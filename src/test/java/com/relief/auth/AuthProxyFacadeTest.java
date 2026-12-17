package com.relief.auth;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.Role;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.UserAccount;
import com.relief.shared.model.VolunteerProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit & integration tests for Member 1:
 * Protection Proxy (RoleAccessControlProxy), Facade (ReliefCoordinatorFacade),
 * and Accounts/Partners/Volunteers validation (DefaultAuthService).
 */
class AuthProxyFacadeTest {

    @Test
    void coordinatorHasFullPermissionsViaProxy() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertEquals("coord_sara", facade.getCurrentUser().getUsername());

        assertDoesNotThrow(() -> facade.registerAccount("helper_coord", "Helper User", Role.WAREHOUSE_STAFF, null));
        assertDoesNotThrow(() -> facade.recordDonation(
                "ITM-RICE", "Fortified Rice Pack (5kg)", "FOOD", 10, LocalDate.now().plusMonths(12), "A-01"));
        assertDoesNotThrow(() -> facade.assemblePresetKit("KIT-COORD-WIN", "WINTER_SHELTER"));

        RequestSummary req = assertDoesNotThrow(() -> facade.submitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.MEDIUM, 6, "ITM-RICE", 10, "Coord test", "MANUAL")));
        assertDoesNotThrow(() -> facade.approveRequest(req.requestId(), "Verified"));
        assertDoesNotThrow(() -> facade.commitAllocation("FIFO"));

        DeliverySummary firstMission = facade.listDeliveryMissions().get(0);
        assertDoesNotThrow(() -> facade.assignVolunteer(firstMission.missionId(), "VOL-01"));

        assertFalse(facade.getInventoryReport().isBlank());
        assertFalse(facade.getPendingNeedsReport().isBlank());
        assertFalse(facade.getDeliveryOutcomesReport().isBlank());
    }

    @Test
    void volunteerBlockedFromApprovingRequestsAndCancellingMissions() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

        // Coordinator prepares a pending request and a committed mission
        RequestSummary req = facade.submitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.LOW, 4, "ITM-RICE", 5, "Pending review", "MANUAL"));
        facade.commitAllocation("FIFO");
        String missionId = facade.listDeliveryMissions().get(0).missionId();

        // Switch to Volunteer
        assertTrue(facade.switchUser("vol_karim").isPresent());

        assertThrows(AccessDeniedException.class,
                () -> facade.approveRequest(req.requestId(), "Volunteer cannot approve"));
        assertThrows(AccessDeniedException.class,
                () -> facade.cancelMission(missionId, "Volunteer cannot cancel"));
    }

    @Test
    void donorCanRecordDonationButBlockedFromKitsAndDispatch() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertTrue(facade.switchUser("donor_nadia").isPresent());

        InventoryItemSummary updated = assertDoesNotThrow(() -> facade.recordDonation(
                "ITM-RICE", "Fortified Rice Pack (5kg)", "FOOD", 15, LocalDate.now().plusMonths(10), "A-02"));
        assertTrue(updated.availableQuantity() >= 135);

        assertThrows(AccessDeniedException.class,
                () -> facade.assemblePresetKit("KIT-DONOR-BLOCK", "FAMILY_FOOD"));
        assertThrows(AccessDeniedException.class,
                () -> facade.assignVolunteer("MSN-001", "VOL-01"));
    }

    @Test
    void customIntakeSubRoleAllowsSubmitButBlocksApprove() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        Set<Permission> intakePerms = DefaultAuthService.buildSubRolePermissions(true, false, false);

        UserAccount intakeOfficer = facade.registerAccount(
                "intake_ali", "Ali Hassan", Role.DONOR, intakePerms);
        assertTrue(intakeOfficer.hasPermission(Permission.INTAKE_REQUEST));
        assertTrue(intakeOfficer.hasPermission(Permission.VIEW_REPORTS));
        assertFalse(intakeOfficer.hasPermission(Permission.REVIEW_REQUEST));

        assertTrue(facade.switchUser("intake_ali").isPresent());

        RequestSummary submitted = assertDoesNotThrow(() -> facade.submitRequest(new RequestIntakeDTO(
                "PART-01", RequestCategory.FOOD, UrgencyLevel.HIGH, 8, "ITM-RICE", 12, "Intake submission", "MANUAL")));
        assertNotNull(submitted.requestId());

        assertThrows(AccessDeniedException.class,
                () -> facade.approveRequest(submitted.requestId(), "Intake officer cannot approve"));
    }

    @Test
    void deniedAccessIsRecordedInProxyAuditLog() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();
        assertTrue(facade.switchUser("vol_karim").isPresent());

        assertThrows(AccessDeniedException.class,
                () -> facade.assemblePresetKit("KIT-DENIED", "FAMILY_FOOD"));

        List<String> auditLog = facade.getAccessAuditLog();
        assertTrue(auditLog.stream().anyMatch(entry ->
                        entry.contains("DENIED")
                                && entry.contains("assemblePresetKit")
                                && entry.contains("vol_karim")),
                "Denied action must appear in RoleAccessControlProxy audit log");

        // Audit log returned to GUI must be immutable
        assertThrows(UnsupportedOperationException.class, () -> auditLog.add("tampered"));

        // Denied attempt must also emit an ACCOUNT_UPDATED security alert on ReliefEventBus
        assertTrue(facade.getEventHistory().stream().anyMatch(e ->
                        e.type() == ReliefEventType.ACCOUNT_UPDATED
                                && "RoleAccessControlProxy".equals(e.sourceModule())
                                && e.message().contains("DENIED")),
                "Denied action must publish ACCOUNT_UPDATED security alert to ReliefEventBus");
    }

    @Test
    void duplicateUsernameThrowsValidationException() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

        // Seeded username collision (exact and case-insensitive)
        assertThrows(ValidationException.class,
                () -> facade.registerAccount("coord_sara", "Duplicate Sara", Role.COORDINATOR, null));
        assertThrows(ValidationException.class,
                () -> facade.registerAccount("COORD_SARA", "Case Duplicate", Role.DONOR, null));

        // Newly registered username collision
        facade.registerAccount("review_hana", "Hana Adel", Role.WAREHOUSE_STAFF,
                DefaultAuthService.SubRolePreset.REVIEW_OFFICER.getPermissions());
        assertThrows(ValidationException.class,
                () -> facade.registerAccount("review_hana", "Another Hana", Role.DONOR, null));
    }

    @Test
    void duplicatePartnerIdAndInvalidEmailThrowValidationException() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

        assertThrows(ValidationException.class,
                () -> facade.registerPartner("PART-01", "Duplicate Partner", "dup@org.example", "CSV", true));
        assertThrows(ValidationException.class,
                () -> facade.registerPartner("PART-99", "Bad Email Org", "not-an-email", "CSV", true));
        assertThrows(ValidationException.class,
                () -> facade.registerPartner("PART-99", "Bad Format Org", "ops@org.example", "XML", true));

        PartnerOrganization created = facade.registerPartner(
                "PART-04", "Hope Community Hub (Fictional)", "ops@hope-hub.example", "json", true);
        assertEquals("JSON", created.preferredFormat());
        assertTrue(created.verified());

        PartnerOrganization unverified = facade.setPartnerVerified("PART-04", false);
        assertFalse(unverified.verified());
    }

    @Test
    void volunteerAvailabilityAndZoneUpdatesWorkThroughFacade() {
        ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

        facade.updateVolunteerAvailability("VOL-01", false);
        VolunteerProfile updated = facade.updateVolunteerZone("VOL-01", "East Zone");

        assertFalse(updated.isAvailable());
        assertEquals("East Zone", updated.getAssignedZone());
    }
}
