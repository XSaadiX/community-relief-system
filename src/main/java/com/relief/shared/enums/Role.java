package com.relief.shared.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Core user roles in the Community Relief Inventory & Volunteer Coordination System.
 * Each role carries a default set of permissions enforced by Member 1's Protection Proxy.
 */
public enum Role {
    COORDINATOR(EnumSet.allOf(Permission.class)),
    WAREHOUSE_STAFF(EnumSet.of(
            Permission.MANAGE_INVENTORY,
            Permission.VIEW_REPORTS,
            Permission.ESCALATE_SHORTAGE
    )),
    DONOR(EnumSet.of(
            Permission.INTAKE_REQUEST,
            Permission.VIEW_REPORTS
    )),
    VOLUNTEER(EnumSet.of(
            Permission.DISPATCH_VOLUNTEER,
            Permission.VIEW_REPORTS
    ));

    private final Set<Permission> defaultPermissions;

    Role(Set<Permission> defaultPermissions) {
        this.defaultPermissions = EnumSet.copyOf(defaultPermissions);
    }

    public Set<Permission> getDefaultPermissions() {
        return EnumSet.copyOf(defaultPermissions);
    }
}
