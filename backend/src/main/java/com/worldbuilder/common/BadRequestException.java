package com.worldbuilder.common;

/** Request is syntactically valid but semantically rejected (e.g. password too long for BCrypt). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
