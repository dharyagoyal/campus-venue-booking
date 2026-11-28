package com.campusbooking.model;

/**
 * Laboratory venue for hands-on technical sessions.
 */
public class Lab extends Venue {

    public Lab(String name, int capacity) {
        super(name, capacity);
    }

    public Lab(Integer id, String name, int capacity) {
        super(id, name, capacity);
    }

    @Override
    public VenueType getType() {
        return VenueType.LAB;
    }
}
