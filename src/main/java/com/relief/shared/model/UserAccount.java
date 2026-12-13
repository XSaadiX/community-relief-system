package com.relief.shared.model;

import com.relief.shared.enums.Permission;
import com.relief.shared.enums.Role;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Represents a user account with role and fine-grained permissions (owned by Member 1).
 */
public final class UserAccount {
    private final String id;
    private final String username;
    private final String fullName;
    private final Role role;
    private final Set<Permission> permissions;

    public UserAccount(String id, String username, String fullName, Role role, Set<Permission> permissions) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
        this.permissions = permissions == null || permissions.isEmpty()
                ? role.getDefaultPermissions()
                : EnumSet.copyOf(permissions);
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public Set<Permission> getPermissions() { return Collections.unmodifiableSet(permissions); }
    public boolean hasPermission(Permission permission) { return permissions.contains(permission); }

    @Override
    public String toString() {
        return fullName + " (" + role + ")";
    }
}
