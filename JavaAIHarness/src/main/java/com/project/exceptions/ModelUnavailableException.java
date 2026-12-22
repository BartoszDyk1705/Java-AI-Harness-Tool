package com.project.exceptions;

/**
 * Unchecked exception thrown when the target LLM endpoint (local or NIM cloud) is unreachable.
 */
public class ModelUnavailableException extends RuntimeException {

    private final String endpointUrl;

    public ModelUnavailableException(String url, String msg) {
        super(msg);
        this.endpointUrl = url;
    }

    public ModelUnavailableException(String url, String msg, Throwable cause) {
        super(msg, cause);
        this.endpointUrl = url;
    }

    public String getEndpointUrl() {
        return endpointUrl;
    }
}
