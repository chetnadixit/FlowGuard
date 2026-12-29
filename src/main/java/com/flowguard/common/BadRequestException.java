package com.flowguard.common;

/** The request is well formed but breaks one of our rules. The message is shown to the caller. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
