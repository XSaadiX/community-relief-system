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
import java.util.regex.Pattern;

/**
 * Module 1: Accounts, Partners & Volunteer Roles (Owned by Member 1).
 * Handles account registration, sub-role permission presets, partner verification,
 * and volunteer availability/zone management.
 */
public class DefaultAuthService implements AuthService {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Set<String> SUPPORTED_FORMATS = Set.of("CSV", "JSON", "PIPE");

    /**
     * Sub-role permission presets for fine-grained role separation (Member 1).
     */
    public enum SubRolePreset {
        INTAKE_OFFICER(EnumSet.of(Permission.INTAKE_REQUEST, Permission.VIEW_REPORTS)),
        REVIEW_OFFICER(EnumSet.of(Permission.REVIEW_REQUEST, Permission.VIEW_REPORTS)),
        DISPATCH_OFFICER(EnumSet.of(Permission.DISPATCH_VOLUNTEER, Permission.UPDATE_DELIVERY, Permission.VIEW_REPORTS));

        private final Set<Permission> permissions;

        SubRolePreset(Set<Permission> permissions) {
            this.permissions = EnumSet.copyOf(permissions);
        }

        public Set<Permission> getPermissions() {
            return EnumSet.copyOf(permissions);
        }
    }

    private final Map<String, UserAccount> accountsByUsername = new LinkedHashMap<>();
    private final Map<String, PartnerOrganization> partnersById = new LinkedHashMap<>();
    private final Map<String, VolunteerProfile> volunteersById = new LinkedHashMap<>();
    private final ReliefEventPublisher eventPublisher;
    private UserAccount currentUser;

    public DefaultAuthService(ReliefEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        seedDefaults();
    }

    /**
     * Helper for building a combined custom sub-role permission set (used by Tab 1 checkboxes and tests).
     * Returns null if no sub-roles are selected so the account falls back to its Role's default permissions.
     */
    public static Set<Permission> buildSubRolePermissions(boolean intake, boolean review, boolean dispatch) {
        EnumSet<Permission> combined = EnumSet.noneOf(Permission.class);
        if (intake) {
            combined.addAll(SubRolePreset.INTAKE_OFFICER.getPermissions());
        }
        if (review) {
            combined.addAll(SubRolePreset.REVIEW_OFFICER.getPermissions());
        }
        if (dispatch) {
            combined.addAll(SubRolePreset.DISPATCH_OFFICER.getPermissions());
        }
        return combined.isEmpty() ? null : combined;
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
        String cleanUsername = requireNonBlank(username, "Username");
        String cleanFullName = requireNonBlank(fullName, "Full name");
        if (role == null) {
            throw new ValidationException("Role is required.");
        }
        boolean duplicate = accountsByUsername.keySet().stream()
                .anyMatch(existing -> existing.equalsIgnoreCase(cleanUsername));
        if (duplicate) {
            throw new ValidationException("Username already exists: " + cleanUsername);
        }

        String id = "USR-" + (accountsByUsername.size() + 1);
        UserAccount account = new UserAccount(id, cleanUsername, cleanFullName, role, customPermissions);
        accountsByUsername.put(cleanUsername, account);
        publishAccountEvent(null, "Registered account " + cleanUsername + " with role " + role);
        return account;
    }

    @Override
    public Optional<UserAccount> loginAs(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        UserAccount found = accountsByUsername.get(username.trim());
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
        String cleanId = requireNonBlank(id, "Partner ID");
        String cleanName = requireNonBlank(name, "Partner name");
        String cleanEmail = requireNonBlank(contactEmail, "Contact email");
        String cleanFormat = requireNonBlank(preferredFormat, "Preferred format").toUpperCase(Locale.ROOT);

        if (partnersById.containsKey(cleanId)) {
            throw new ValidationException("Partner ID already exists: " + cleanId);
        }
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            throw new ValidationException("Invalid partner contact email: " + cleanEmail);
        }
        if (!SUPPORTED_FORMATS.contains(cleanFormat)) {
            throw new ValidationException("Unsupported partner format '" + cleanFormat + "'. Expected CSV, JSON, or PIPE.");
        }

        PartnerOrganization partner = new PartnerOrganization(cleanId, cleanName, cleanEmail, cleanFormat, verified);
        partnersById.put(cleanId, partner);
        publishAccountEvent(cleanId, "Registered partner " + cleanId + " (" + cleanName + ")");
        return partner;
    }

    @Override
    public List<PartnerOrganization> listPartners() {
        return List.copyOf(partnersById.values());
    }

    @Override
    public Optional<PartnerOrganization> findPartnerById(String partnerId) {
        if (partnerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(partnersById.get(partnerId.trim()));
    }

    @Override
    public VolunteerProfile registerVolunteer(String id, String fullName, String phone, String availabilityWindow, String assignedZone) {
        String cleanId = requireNonBlank(id, "Volunteer ID");
        String cleanName = requireNonBlank(fullName, "Volunteer full name");
        String cleanPhone = requireNonBlank(phone, "Volunteer phone");
        String cleanWindow = requireNonBlank(availabilityWindow, "Availability window");
        String cleanZone = requireNonBlank(assignedZone, "Assigned zone");

        if (volunteersById.containsKey(cleanId)) {
            throw new ValidationException("Volunteer ID already exists: " + cleanId);
        }

        VolunteerProfile volunteer = new VolunteerProfile(cleanId, cleanName, cleanPhone, cleanWindow, cleanZone, true);
        volunteersById.put(cleanId, volunteer);
        publishAccountEvent(null, "Registered volunteer " + cleanId + " (" + cleanName + ") in " + cleanZone);
        return volunteer;
    }

    @Override
    public void updateVolunteerAvailability(String volunteerId, boolean available) {
        VolunteerProfile profile = requireVolunteer(volunteerId);
        profile.setAvailable(available);
        publishAccountEvent(null, "Updated volunteer " + profile.getId() + " availability=" + (available ? "Available" : "Busy"));
    }

    public VolunteerProfile updateVolunteerZone(String volunteerId, String newZone) {
        VolunteerProfile profile = requireVolunteer(volunteerId);
        String cleanZone = requireNonBlank(newZone, "Assigned zone");
        profile.setAssignedZone(cleanZone);
        publishAccountEvent(null, "Updated volunteer " + profile.getId() + " zone=" + cleanZone);
        return profile;
    }

    public VolunteerProfile updateVolunteerAvailabilityWindow(String volunteerId, String newWindow) {
        VolunteerProfile profile = requireVolunteer(volunteerId);
        String cleanWindow = requireNonBlank(newWindow, "Availability window");
        profile.setAvailabilityWindow(cleanWindow);
        publishAccountEvent(null, "Updated volunteer " + profile.getId() + " window=" + cleanWindow);
        return profile;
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
        if (partnerId == null || !partnersById.containsKey(partnerId.trim())) {
            throw new ValidationException("Unknown partner ID: " + partnerId);
        }
        String cleanId = partnerId.trim();
        PartnerOrganization existing = partnersById.get(cleanId);
        PartnerOrganization updated = new PartnerOrganization(
                existing.id(), existing.name(), existing.contactEmail(), existing.preferredFormat(), verified);
        partnersById.put(cleanId, updated);
        publishAccountEvent(cleanId, "Updated partner " + cleanId + " verified=" + verified);
        return updated;
    }

    private VolunteerProfile requireVolunteer(String volunteerId) {
        if (volunteerId == null || !volunteersById.containsKey(volunteerId.trim())) {
            throw new ValidationException("Unknown volunteer ID: " + volunteerId);
        }
        return volunteersById.get(volunteerId.trim());
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        return value.trim();
    }

    private void publishAccountEvent(String partnerId, String message) {
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ACCOUNT_UPDATED, "AuthService", partnerId, message));
        }
    }
}