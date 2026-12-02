package com.nsawam.cannery.exception;

/**
 * Base type for every reason the tally refuses to report totals. Catching this tells
 * the caller the night's figures cannot be trusted, whatever the specific cause.
 */
public abstract class TallyException extends RuntimeException {

    protected TallyException(String message) {
        super(message);
    }

    protected TallyException(String message, Throwable cause) {
        super(message, cause);
    }
}
