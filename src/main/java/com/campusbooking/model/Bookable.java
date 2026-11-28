package com.campusbooking.model;

/**
 * Contract for any campus resource that has a seating capacity and can host attendees.
 */
public interface Bookable {

    int getCapacity();

    boolean canAccommodate(int attendees);

    /**
     * Returns how many seats remain unused (or a negative number if over capacity).
     */
    default int remainingSeats(int attendees) {
        if (attendees <= 0) {
            throw new IllegalArgumentException("Attendees must be positive.");
        }
        return getCapacity() - attendees;
    }
}
