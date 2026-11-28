package com.campusbooking.model;

/**
 * Base class for campus venues ({@link Auditorium}, {@link SeminarHall}, {@link Lab}).
 * A {@code null} {@code id} represents a new venue not yet saved in the database;
 * a positive {@code id} represents a persisted row from {@code venues}.
 */
public abstract class Venue implements Bookable {

    private final Integer id;
    private String name;
    private int capacity;

    /**
     * Creates a new unsaved venue (with {@code id = null}).
     */
    protected Venue(String name, int capacity) {
        this(null, name, capacity);
    }

    /**
     * Creates a venue loaded from the database (with a positive {@code id}).
     */
    protected Venue(Integer id, String name, int capacity) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Venue id must be positive when provided.");
        }
        this.id = id;
        this.name = validateName(name);
        this.capacity = validateCapacity(capacity);
    }

    public abstract VenueType getType();

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = validateName(name);
    }

    @Override
    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = validateCapacity(capacity);
    }

    @Override
    public boolean canAccommodate(int attendees) {
        if (attendees <= 0) {
            throw new IllegalArgumentException("Attendees must be positive.");
        }
        return attendees <= capacity;
    }

    private static String validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Venue name must not be blank.");
        }
        return name.trim();
    }

    private static int validateCapacity(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Venue capacity must be positive.");
        }
        return capacity;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id
                + ", name='" + name + '\''
                + ", type=" + getType()
                + ", capacity=" + capacity + '}';
    }
}
