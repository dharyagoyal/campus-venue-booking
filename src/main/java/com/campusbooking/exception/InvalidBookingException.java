package com.campusbooking.exception;

/**
 * Thrown when a booking request or state transition violates validity rules
 * (such as past dates, missing remarks on rejection, or invalid booking status).
 */
public class InvalidBookingException extends BookingException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
