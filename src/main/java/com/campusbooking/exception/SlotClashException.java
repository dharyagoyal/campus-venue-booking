package com.campusbooking.exception;

/**
 * Thrown when a booking time window overlaps an existing APPROVED booking for the same venue.
 */
public class SlotClashException extends BookingException {

    public SlotClashException(String message) {
        super(message);
    }
}
