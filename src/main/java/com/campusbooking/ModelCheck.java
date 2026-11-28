package com.campusbooking;

import com.campusbooking.model.Admin;
import com.campusbooking.model.Auditorium;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.Faculty;
import com.campusbooking.model.Lab;
import com.campusbooking.model.SeminarHall;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Offline verification of Phase 2 model classes, polymorphism, capacity rules, and time overlap logic.
 */
public class ModelCheck {

    public static void main(String[] args) {
        System.out.println("=== User Polymorphism ===");
        List<User> users = List.of(
                new Admin(1, "Dr. Rao", "rao@campus.edu", "hash1"),
                new ClubLead("Asha", "asha@campus.edu", "hash2"),
                new Faculty(2, "Prof. Nair", "nair@campus.edu", "hash3")
        );
        for (User user : users) {
            System.out.println(user.getDashboardTitle()
                    + " | role=" + user.getRole()
                    + " | manageVenues=" + user.canManageVenues()
                    + " | approveBookings=" + user.canApproveBookings()
                    + " | savedId=" + user.getId());
        }

        System.out.println("\n=== Venue Polymorphism & Capacity Checks ===");
        List<Venue> venues = List.of(
                new Auditorium(1, "Main Auditorium", 500),
                new SeminarHall(2, "Seminar Hall A", 120),
                new Lab("Robotics Lab", 40)
        );
        for (Venue venue : venues) {
            System.out.println(venue + " | remainingFor30=" + venue.remainingSeats(30));
        }

        Venue hall = venues.get(1); // capacity 120
        printResult("Capacity below limit (80 <= 120)", hall.canAccommodate(80));
        printResult("Capacity equal to limit (120 <= 120)", hall.canAccommodate(120));
        printResult("Capacity above limit (150 <= 120 rejected)", !hall.canAccommodate(150));

        System.out.println("\n=== Event & Booking Checks ===");
        CampusEvent event = new CampusEvent(2, "OOP Workshop", "Hands-on Java session", 80);
        LocalDateTime baseStart = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime baseEnd = LocalDateTime.of(2026, 12, 1, 12, 0);

        Booking newBooking = new Booking(1, 2, baseStart, baseEnd);
        Booking savedBooking = new Booking(
                10, 1, 2, baseStart, baseEnd,
                BookingStatus.APPROVED, 1, "Approved for workshop", baseStart.minusDays(1)
        );
        System.out.println("Event: " + event);
        System.out.println("New booking (unsaved): " + newBooking);
        System.out.println("Saved booking: " + savedBooking);

        // 10:00-12:00 vs 11:00-13:00 -> overlaps
        printResult("Overlapping times (11:00-13:00)",
                savedBooking.overlaps(LocalDateTime.of(2026, 12, 1, 11, 0),
                        LocalDateTime.of(2026, 12, 1, 13, 0)));

        // 10:00-12:00 vs 12:00-14:00 -> back-to-back, does NOT overlap
        printResult("Back-to-back times (12:00-14:00 allowed)",
                !savedBooking.overlaps(LocalDateTime.of(2026, 12, 1, 12, 0),
                        LocalDateTime.of(2026, 12, 1, 14, 0)));

        // 10:00-12:00 vs 10:30-11:30 -> contained, overlaps
        printResult("Contained times (10:30-11:30)",
                savedBooking.overlaps(LocalDateTime.of(2026, 12, 1, 10, 30),
                        LocalDateTime.of(2026, 12, 1, 11, 30)));

        // 10:00-12:00 vs 14:00-16:00 -> separate, does NOT overlap
        printResult("Separate times (14:00-16:00)",
                !savedBooking.overlaps(LocalDateTime.of(2026, 12, 1, 14, 0),
                        LocalDateTime.of(2026, 12, 1, 16, 0)));

        printResult("Reject end == start",
                rejectsInvalidTimeRange(baseStart, baseStart));
        printResult("Reject end < start",
                rejectsInvalidTimeRange(baseEnd, baseStart));
    }

    private static boolean rejectsInvalidTimeRange(LocalDateTime start, LocalDateTime end) {
        try {
            new Booking(1, 2, start, end);
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static void printResult(String label, boolean passed) {
        System.out.println((passed ? "PASS" : "FAIL") + ": " + label);
    }
}
