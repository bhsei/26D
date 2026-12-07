package com.newera.pos.application.interfaces;

/**
 * The local database cannot be read or written. A repository throws it, so the handler can treat the stored data
 * as not available (UC4 extension 2a, DSD startUp).
 */
public class StorageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
