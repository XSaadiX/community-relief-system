package com.relief.shared.enums;

/**
 * Fine-grained operational permissions checked by RoleAccessControlProxy (Member 1 — Proxy pattern).
 */
public enum Permission {
    MANAGE_ACCOUNTS,
    INTAKE_REQUEST,
    REVIEW_REQUEST,
    MANAGE_INVENTORY,
    RUN_ALLOCATION,
    DISPATCH_VOLUNTEER,
    VIEW_REPORTS,
    ESCALATE_SHORTAGE
}
