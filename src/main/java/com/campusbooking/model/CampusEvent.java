package com.campusbooking.model;

/**
 * Represents an event in the {@code events} table.
 * Named {@code CampusEvent} to avoid colliding with {@code java.awt.Event} in Swing UI code.
 * A {@code null} {@code id} represents a new event not yet saved in the database.
 */
public class CampusEvent {

    private final Integer id;
    private final int organizerId;
    private String title;
    private String description;
    private int expectedAttendees;

    /**
     * Creates a new unsaved event (with {@code id = null}).
     */
    public CampusEvent(int organizerId, String title, String description, int expectedAttendees) {
        this(null, organizerId, title, description, expectedAttendees);
    }

    /**
     * Creates an event loaded from the database (with a positive {@code id}).
     */
    public CampusEvent(Integer id, int organizerId, String title, String description, int expectedAttendees) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Event id must be positive when provided.");
        }
        if (organizerId <= 0) {
            throw new IllegalArgumentException("Organizer id must be positive.");
        }
        this.id = id;
        this.organizerId = organizerId;
        this.title = validateTitle(title);
        this.description = description;
        this.expectedAttendees = validateAttendees(expectedAttendees);
    }

    public Integer getId() {
        return id;
    }

    public int getOrganizerId() {
        return organizerId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = validateTitle(title);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getExpectedAttendees() {
        return expectedAttendees;
    }

    public void setExpectedAttendees(int expectedAttendees) {
        this.expectedAttendees = validateAttendees(expectedAttendees);
    }

    private static String validateTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Event title must not be blank.");
        }
        return title.trim();
    }

    private static int validateAttendees(int expectedAttendees) {
        if (expectedAttendees <= 0) {
            throw new IllegalArgumentException("Expected attendees must be positive.");
        }
        return expectedAttendees;
    }

    @Override
    public String toString() {
        return "CampusEvent{id=" + id
                + ", organizerId=" + organizerId
                + ", title='" + title + '\''
                + ", expectedAttendees=" + expectedAttendees + '}';
    }
}
