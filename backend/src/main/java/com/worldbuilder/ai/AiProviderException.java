package com.worldbuilder.ai;

/** The upstream AI provider failed (network, auth, quota, …). Maps to 502. */
public class AiProviderException extends RuntimeException {

    public AiProviderException(String message) {
        super(message);
    }

    public AiProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
