package com.flowguard.common;

/** The request clashes with data that already exists. The message is shown to the caller. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
