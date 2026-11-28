package com.campusbooking.model;

import java.time.LocalDateTime;

/**
 * Represents a venue booking request in the {@code bookings} table.
 * A {@code null} {@code id} (and {@code null} {@code createdAt}) indicates a new unsaved request;
 * a positive {@code id} indicates a persisted booking loaded from the database.
 */
public class Booking {

    private final Integer id;
    private final int eventId;
    private final int venueId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BookingStatus status;
    private Integer reviewedBy;
    private String remarks;
    private final LocalDateTime createdAt;

    /**
     * Creates a new booking request (no database {@code id}, status {@link BookingStatus#PENDING}).
     */
    public Booking(int eventId, int venueId, LocalDateTime startTime, LocalDateTime endTime) {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Event id must be positive.");
        }
        if (venueId <= 0) {
            throw new IllegalArgumentException("Venue id must be positive.");
        }
        validateTimeRange(startTime, endTime);

        this.id = null;
        this.eventId = eventId;
        this.venueId = venueId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = BookingStatus.PENDING;
        this.reviewedBy = null;
        this.remarks = null;
        this.createdAt = null;
    }

    /**
     * Creates a booking loaded from the database, including review details and creation timestamp.
     */
    public Booking(
            Integer id,
            int eventId,
            int venueId,
            LocalDateTime startTime,
            LocalDateTime endTime,
            BookingStatus status,
            Integer reviewedBy,
            String remarks,
            LocalDateTime createdAt) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Saved booking id must be positive.");
        }
        if (eventId <= 0) {
            throw new IllegalArgumentException("Event id must be positive.");
        }
        if (venueId <= 0) {
            throw new IllegalArgumentException("Venue id must be positive.");
        }
        validateTimeRange(startTime, endTime);
        if (status == null) {
            throw new IllegalArgumentException("Booking status must not be null.");
        }
        if (reviewedBy != null && reviewedBy <= 0) {
            throw new IllegalArgumentException("Reviewer id must be positive when provided.");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Created timestamp must not be null for a saved booking.");
        }

        this.id = id;
        this.eventId = eventId;
        this.venueId = venueId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.reviewedBy = reviewedBy;
        this.remarks = remarks;
        this.createdAt = createdAt;
    }

    /**
     * Checks whether this booking's time window overlaps {@code [start, end)}.
     * Back-to-back times (e.g., 10:00–12:00 and 12:00–14:00) do NOT overlap.
     */
    public boolean overlaps(LocalDateTime start, LocalDateTime end) {
        validateTimeRange(start, end);
        return this.startTime.isBefore(end) && start.isBefore(this.endTime);
    }

    public Integer getId() {
        return id;
    }

    public int getEventId() {
        return eventId;
    }

    public int getVenueId() {
        return venueId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        validateTimeRange(startTime, endTime);
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Booking status must not be null.");
        }
        this.status = status;
    }

    public Integer getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(Integer reviewedBy) {
        if (reviewedBy != null && reviewedBy <= 0) {
            throw new IllegalArgumentException("Reviewer id must be positive when provided.");
        }
        this.reviewedBy = reviewedBy;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    private static void validateTimeRange(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Start time and end time must not be null.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("End time must be strictly after start time.");
        }
    }

    @Override
    public String toString() {
        return "Booking{id=" + id
                + ", eventId=" + eventId
                + ", venueId=" + venueId
                + ", startTime=" + startTime
                + ", endTime=" + endTime
                + ", status=" + status
                + ", reviewedBy=" + reviewedBy + '}';
    }
}
