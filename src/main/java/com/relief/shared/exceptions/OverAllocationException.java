package com.relief.shared.exceptions;

/**
 * Thrown by AllocationEngine / ReservationLedger (Member 4) when requested stock exceeds available stock.
 */
public class OverAllocationException extends RuntimeException {
    public OverAllocationException(String message) {
        super(message);
    }
}
