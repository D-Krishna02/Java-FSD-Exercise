package com.example.approvalflow.exception;

/** Thrown when a workflow action is not allowed from the request's current status (HTTP 409). */
public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
