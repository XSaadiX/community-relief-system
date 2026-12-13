package com.relief.shared.exceptions;

/**
 * Thrown by RoleAccessControlProxy (Member 1 — Protection Proxy) when the active user lacks permission.
 */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
