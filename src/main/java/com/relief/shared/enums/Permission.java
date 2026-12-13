package com.relief.shared.enums;

/**
 * Fine-grained operational permissions checked by RoleAccessControlProxy (Member 1 — Proxy pattern).
 */
public enum Permission {
    MANAGE_ACCOUNTS,
    INTAKE_REQUEST,
    REVIEW_REQUEST,
    /** Record an incoming donation batch (warehouse staff and donors). */
    RECORD_DONATION,
    /** Assemble / modify aid kits and other warehouse-only inventory changes. */
    MANAGE_INVENTORY,
    RUN_ALLOCATION,
    /** Dispatcher control: assign volunteers, schedule pickups, cancel, retry, undo. */
    DISPATCH_VOLUNTEER,
    /** Field updates by the volunteer on the road: start transit, confirm handoff, report failure. */
    UPDATE_DELIVERY,
    VIEW_REPORTS,
    ESCALATE_SHORTAGE
}
