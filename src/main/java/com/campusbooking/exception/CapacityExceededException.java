package com.campusbooking.exception;

/**
 * Thrown when an event's expected attendees exceed the target venue's capacity.
 */
public class CapacityExceededException extends BookingException {

    public CapacityExceededException(String message) {
        super(message);
    }
}
