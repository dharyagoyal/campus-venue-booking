-- Campus Venue and Event Booking Database Schema (MySQL 8)

CREATE DATABASE IF NOT EXISTS campus_booking;
USE campus_booking;

-- Users of the system (admins, club leads, faculty)
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'CLUB_LEAD', 'FACULTY') NOT NULL
);

-- Campus venues available for booking
CREATE TABLE IF NOT EXISTS venues (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    type ENUM('AUDITORIUM', 'SEMINAR_HALL', 'LAB') NOT NULL,
    capacity INT NOT NULL,
    CONSTRAINT chk_venues_capacity_positive CHECK (capacity > 0)
);

-- Events created by club leads or faculty
CREATE TABLE IF NOT EXISTS events (
    id INT AUTO_INCREMENT PRIMARY KEY,
    organizer_id INT NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    expected_attendees INT NOT NULL,
    CONSTRAINT fk_events_organizer FOREIGN KEY (organizer_id) REFERENCES users(id),
    CONSTRAINT chk_events_attendees_positive CHECK (expected_attendees > 0)
);

-- Venue booking requests for events
CREATE TABLE IF NOT EXISTS bookings (
    id INT AUTO_INCREMENT PRIMARY KEY,
    event_id INT NOT NULL,
    venue_id INT NOT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    reviewed_by INT NULL,
    remarks VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bookings_event FOREIGN KEY (event_id) REFERENCES events(id),
    CONSTRAINT fk_bookings_venue FOREIGN KEY (venue_id) REFERENCES venues(id),
    CONSTRAINT fk_bookings_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id),
    CONSTRAINT chk_bookings_time_order CHECK (end_time > start_time)
);
