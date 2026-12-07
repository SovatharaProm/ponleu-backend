package com.ponleu.integration;

public class CamdxException extends RuntimeException {

    public CamdxException(String message) {
        super(message);
    }

    public CamdxException(String message, Throwable cause) {
        super(message, cause);
    }
}
