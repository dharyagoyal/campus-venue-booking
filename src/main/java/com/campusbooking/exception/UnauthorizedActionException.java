package com.campusbooking.exception;

/**
 * Thrown when a user attempts an action their role or ownership does not permit.
 */
public class UnauthorizedActionException extends BookingException {

    public UnauthorizedActionException(String message) {
        super(message);
    }
}
