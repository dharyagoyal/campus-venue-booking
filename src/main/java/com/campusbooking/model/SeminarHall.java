package com.campusbooking.model;

/**
 * Mid-sized seminar hall for talks, workshops, and guest lectures.
 */
public class SeminarHall extends Venue {

    public SeminarHall(String name, int capacity) {
        super(name, capacity);
    }

    public SeminarHall(Integer id, String name, int capacity) {
        super(id, name, capacity);
    }

    @Override
    public VenueType getType() {
        return VenueType.SEMINAR_HALL;
    }
}
