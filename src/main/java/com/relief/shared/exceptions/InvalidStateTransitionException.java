package com.relief.shared.exceptions;

/**
 * Thrown by DeliveryState implementations (Member 5 — State pattern) on illegal lifecycle transitions.
 */
public class InvalidStateTransitionException extends RuntimeException {
    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
