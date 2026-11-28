package com.campusbooking.exception;

/**
 * Base checked exception for booking business rule and permission errors.
 */
public class BookingException extends Exception {

    public BookingException(String message) {
        super(message);
    }

    public BookingException(String message, Throwable cause) {
        super(message, cause);
    }
}
