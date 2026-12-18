package com.relief.shared.enums;

/**
 * Domain events broadcast via Member 6's Observer pattern (ReliefEventBus).
 */
public enum ReliefEventType {
    ACCOUNT_UPDATED,
    DONATION_RECORDED,
    KIT_ASSEMBLED,
    STOCK_LOW,
    REQUEST_SUBMITTED,
    REQUEST_APPROVED,
    REQUEST_REJECTED,
    ALLOCATION_COMMITTED,
    ALLOCATION_ROLLED_BACK,
    DISPATCH_UPDATED,
    SHORTAGE_ESCALATED
}
