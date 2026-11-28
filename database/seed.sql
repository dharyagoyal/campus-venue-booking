-- Sample seed data for Phase 1 (venues only, no users yet)

USE campus_booking;

INSERT IGNORE INTO venues (name, type, capacity) VALUES
    ('Main Auditorium', 'AUDITORIUM', 500),
    ('Seminar Hall A', 'SEMINAR_HALL', 120),
    ('Seminar Hall B', 'SEMINAR_HALL', 80),
    ('Computer Lab 1', 'LAB', 60),
    ('Robotics Lab', 'LAB', 40);
