package com.campusbooking.exception;

/**
 * Checked exception thrown when a database (JDBC) operation fails.
 * Preserves the original {@link java.sql.SQLException} as its cause.
 */
public class DataAccessException extends Exception {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
