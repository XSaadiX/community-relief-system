package com.relief.shared.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Core user roles in the Community Relief Inventory & Volunteer Coordination System.
 * Each role carries a default set of permissions enforced by Member 1's Protection Proxy.
 *
 * Role separation (TA spec: "Coordinators, donors, warehouse staff, and volunteers require tailored access"):
 * <ul>
 *   <li>COORDINATOR — everything (accounts, review, allocation, full dispatch control, escalation).</li>
 *   <li>WAREHOUSE_STAFF — records donations, assembles kits, escalates shortages.</li>
 *   <li>DONOR — may only record (pledge) donations and view reports; cannot build kits, review, or dispatch.</li>
 *   <li>VOLUNTEER — may only progress a delivery in the field (start transit / confirm handoff / report failure);
 *       cannot assign, cancel, retry, or undo missions (those need DISPATCH_VOLUNTEER).</li>
 * </ul>
 * Intake / Review / Dispatch sub-roles are created by Member 1 as custom permission sets.
 */
public enum Role {
    COORDINATOR(EnumSet.allOf(Permission.class)),
    WAREHOUSE_STAFF(EnumSet.of(
            Permission.RECORD_DONATION,
            Permission.MANAGE_INVENTORY,
            Permission.VIEW_REPORTS,
            Permission.ESCALATE_SHORTAGE
    )),
    DONOR(EnumSet.of(
            Permission.RECORD_DONATION,
            Permission.VIEW_REPORTS
    )),
    VOLUNTEER(EnumSet.of(
            Permission.UPDATE_DELIVERY,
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
