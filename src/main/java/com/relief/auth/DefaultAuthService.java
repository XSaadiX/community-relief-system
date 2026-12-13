package com.relief.auth;

import com.relief.shared.contracts.AuthService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.Role;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.UserAccount;
import com.relief.shared.model.VolunteerProfile;

import java.util.*;

/**
 * Starter implementation for Module 1: Accounts, Partners & Volunteer Roles (Owned by Member 1).
 */
public class DefaultAuthService implements AuthService {
    private final Map<String, UserAccount> accountsByUsername = new LinkedHashMap<>();
    private final Map<String, PartnerOrganization> partnersById = new LinkedHashMap<>();
    private final Map<String, VolunteerProfile> volunteersById = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;
    private UserAccount currentUser;

    public DefaultAuthService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        seedDefaults();
    }

    private void seedDefaults() {
        // Fictional demo accounts for all 4 roles
        UserAccount coordinator = registerAccount("coord_sara", "Sara Mansour", Role.COORDINATOR, null);
        registerAccount("warehouse_omar", "Omar Khaled", Role.WAREHOUSE_STAFF, null);
        registerAccount("donor_nadia", "Nadia Fathy", Role.DONOR, null);
        registerAccount("vol_karim", "Karim Adel", Role.VOLUNTEER, null);
        this.currentUser = coordinator;

        // Fictional partner organizations
        registerPartner("PART-01", "Nile Valley Community Kitchen (Fictional)", "ops@nile-kitchen.example", "CSV", true);
        registerPartner("PART-02", "Delta Youth Shelter Network (Fictional)", "intake@delta-shelter.example", "JSON", true);
        registerPartner("PART-03", "Oasis Family Support Center (Fictional)", "help@oasis-support.example", "PIPE", true);

        // Fictional volunteers
        registerVolunteer("VOL-01", "Karim Adel", "+20-100-000-0001", "Mon-Fri 09:00-17:00", "North Zone");
        registerVolunteer("VOL-02", "Mona Tarek", "+20-100-000-0002", "Daily 10:00-18:00", "Central Zone");
        registerVolunteer("VOL-03", "Youssef Nabil", "+20-100-000-0003", "Weekends 08:00-20:00", "South Zone");
    }

    @Override
    public UserAccount registerAccount(String username, String fullName, Role role, Set<Permission> customPermissions) {
        // TODO(Member-1): Add duplicate username validation, custom sub-role presets (Intake/Review/Dispatch), and edit support.
        String id = "USR-" + (accountsByUsername.size() + 1);
        UserAccount account = new UserAccount(id, username, fullName, role, customPermissions);
        accountsByUsername.put(username, account);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ACCOUNT_UPDATED, "AuthService", null,
                    "Registered account " + username + " with role " + role));
        }
        return account;
    }

    @Override
    public Optional<UserAccount> loginAs(String username) {
        UserAccount found = accountsByUsername.get(username);
        if (found != null) {
            this.currentUser = found;
        }
        return Optional.ofNullable(found);
    }

    @Override
    public UserAccount getCurrentUser() {
        return currentUser;
    }

    @Override
    public List<UserAccount> listAccounts() {
        return List.copyOf(accountsByUsername.values());
    }

    @Override
    public PartnerOrganization registerPartner(String id, String name, String contactEmail, String preferredFormat, boolean verified) {
        // TODO(Member-1): Add duplicate partner ID and email format validation.
        PartnerOrganization partner = new PartnerOrganization(id, name, contactEmail, preferredFormat, verified);
        partnersById.put(id, partner);
        return partner;
    }

    @Override
    public List<PartnerOrganization> listPartners() {
        return List.copyOf(partnersById.values());
    }

    @Override
    public Optional<PartnerOrganization> findPartnerById(String partnerId) {
        return Optional.ofNullable(partnersById.get(partnerId));
    }

    @Override
    public VolunteerProfile registerVolunteer(String id, String fullName, String phone, String availabilityWindow, String assignedZone) {
        VolunteerProfile volunteer = new VolunteerProfile(id, fullName, phone, availabilityWindow, assignedZone, true);
        volunteersById.put(id, volunteer);
        return volunteer;
    }

    @Override
    public void updateVolunteerAvailability(String volunteerId, boolean available) {
        VolunteerProfile profile = volunteersById.get(volunteerId);
        if (profile != null) {
            profile.setAvailable(available);
        }
    }

    @Override
    public List<VolunteerProfile> listVolunteers() {
        return List.copyOf(volunteersById.values());
    }

    @Override
    public List<VolunteerProfile> listAvailableVolunteers() {
        return volunteersById.values().stream().filter(VolunteerProfile::isAvailable).toList();
    }

    @Override
    public PartnerOrganization setPartnerVerified(String partnerId, boolean verified) {
        PartnerOrganization existing = partnersById.get(partnerId);
        if (existing == null) {
            throw new ValidationException("Unknown partner ID: " + partnerId);
        }
        PartnerOrganization updated = new PartnerOrganization(
                existing.id(), existing.name(), existing.contactEmail(), existing.preferredFormat(), verified);
        partnersById.put(partnerId, updated);
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ACCOUNT_UPDATED, "AuthService", partnerId,
                    "Updated partner " + partnerId + " verified=" + verified));
        }
        return updated;
    }
}
