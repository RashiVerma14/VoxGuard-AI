package com.voxguard.exception;

public class DuplicateEventException extends RuntimeException {
    private final String idempotencyKey;

    public DuplicateEventException(String message, String idempotencyKey) {
        super(message);
        this.idempotencyKey = idempotencyKey;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
