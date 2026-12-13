package com.relief.shared.exceptions;

/**
 * Thrown when incoming request or inventory data fails required-field or business validation.
 */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
