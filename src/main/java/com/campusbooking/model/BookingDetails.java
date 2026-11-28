package com.campusbooking.model;

/**
 * Read-only view combining a {@link Booking} with its event, organizer, and venue display details.
 */
public class BookingDetails {

    private final Booking booking;
    private final String eventTitle;
    private final String organizerName;
    private final String venueName;
    private final int expectedAttendees;

    public BookingDetails(
            Booking booking,
            String eventTitle,
            String organizerName,
            String venueName,
            int expectedAttendees) {
        this.booking = booking;
        this.eventTitle = eventTitle;
        this.organizerName = organizerName;
        this.venueName = venueName;
        this.expectedAttendees = expectedAttendees;
    }

    public Booking getBooking() {
        return booking;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public String getOrganizerName() {
        return organizerName;
    }

    public String getVenueName() {
        return venueName;
    }

    public int getExpectedAttendees() {
        return expectedAttendees;
    }
}
