package com.campusbooking.model;

/**
 * Large auditorium venue for major campus events.
 */
public class Auditorium extends Venue {

    public Auditorium(String name, int capacity) {
        super(name, capacity);
    }

    public Auditorium(Integer id, String name, int capacity) {
        super(id, name, capacity);
    }

    @Override
    public VenueType getType() {
        return VenueType.AUDITORIUM;
    }
}
