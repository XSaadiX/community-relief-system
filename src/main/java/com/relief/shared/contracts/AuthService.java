package com.relief.shared.contracts;

import com.relief.shared.enums.Permission;
import com.relief.shared.enums.Role;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.UserAccount;
import com.relief.shared.model.VolunteerProfile;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Contract for Module 1: Accounts, Partners & Volunteer Roles (Owned by Member 1).
 */
public interface AuthService {
    UserAccount registerAccount(String username, String fullName, Role role, Set<Permission> customPermissions);
    Optional<UserAccount> loginAs(String username);
    UserAccount getCurrentUser();
    List<UserAccount> listAccounts();

    PartnerOrganization registerPartner(String id, String name, String contactEmail, String preferredFormat, boolean verified);
    List<PartnerOrganization> listPartners();
    Optional<PartnerOrganization> findPartnerById(String partnerId);

    VolunteerProfile registerVolunteer(String id, String fullName, String phone, String availabilityWindow, String assignedZone);
    void updateVolunteerAvailability(String volunteerId, boolean available);
    List<VolunteerProfile> listVolunteers();
    List<VolunteerProfile> listAvailableVolunteers();

    /**
     * Toggles a partner organization's verified flag (Tab 1 "Verified" toggle).
     * Throws ValidationException for an unknown partner ID.
     */
    PartnerOrganization setPartnerVerified(String partnerId, boolean verified);
}
