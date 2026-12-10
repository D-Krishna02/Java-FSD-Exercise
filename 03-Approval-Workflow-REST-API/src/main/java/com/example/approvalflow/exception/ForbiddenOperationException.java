package com.example.approvalflow.exception;

/** Thrown when a user's role does not allow the action, e.g. a USER approving (HTTP 403). */
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) {
        super(message);
    }
}
