package com.voxguard.exception;

public class InvariantViolationException extends RuntimeException {
    private final String invariantId;

    public InvariantViolationException(String invariantId, String message) {
        super(message);
        this.invariantId = invariantId;
    }

    public String getInvariantId() {
        return invariantId;
    }
}
