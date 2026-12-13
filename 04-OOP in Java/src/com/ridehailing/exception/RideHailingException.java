package com.ridehailing.exception;

/**
 * Base checked exception for all domain/business failures in the Chennai Ride App.
 */
public class RideHailingException extends Exception {
    public RideHailingException(String message) {
        super(message);
    }

    public RideHailingException(String message, Throwable cause) {
        super(message, cause);
    }
}
