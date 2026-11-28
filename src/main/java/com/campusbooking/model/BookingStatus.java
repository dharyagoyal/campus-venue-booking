package com.campusbooking.model;

/**
 * Booking lifecycle states matching the {@code bookings.status} ENUM in {@code database/schema.sql}.
 */
public enum BookingStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}
