package com.campusbooking;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.dao.EventDao;
import com.campusbooking.dao.UserDao;
import com.campusbooking.dao.VenueDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.Admin;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.SeminarHall;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Integration check for all Phase 3 DAOs against the real MySQL database.
 */
public class DaoCheck {

    private static boolean allPassed = true;

    public static void main(String[] args) {
        UserDao userDao = new UserDao();
        VenueDao venueDao = new VenueDao();
        EventDao eventDao = new EventDao();
        BookingDao bookingDao = new BookingDao();

        String suffix = String.valueOf(System.currentTimeMillis());
        Integer organizerId = null;
        Integer reviewerId = null;
        Integer venueId = null;
        Integer eventId = null;
        Integer bookingId = null;

        try {
            // 1. UserDao CRUD + findByEmail + duplicate email rejection
            User organizer = userDao.save(new ClubLead(
                    "Test Lead " + suffix,
                    "lead_" + suffix + "@test.campus.edu",
                    "DUMMY_HASH_FOR_TEST"));
            organizerId = organizer.getId();
            check("UserDao.save assigns id and returns ClubLead",
                    organizerId != null && organizer instanceof ClubLead);

            User reviewer = userDao.save(new Admin(
                    "Test Admin " + suffix,
                    "admin_" + suffix + "@test.campus.edu",
                    "DUMMY_HASH_FOR_TEST"));
            reviewerId = reviewer.getId();
            check("UserDao.save maps Admin subclass",
                    reviewerId != null && reviewer instanceof Admin);

            Optional<User> foundUser = userDao.findById(organizerId);
            check("UserDao.findById returns saved user",
                    foundUser.isPresent() && foundUser.get().getEmail().equals(organizer.getEmail()));

            Optional<User> foundByEmail = userDao.findByEmail(organizer.getEmail());
            check("UserDao.findByEmail returns saved user",
                    foundByEmail.isPresent() && foundByEmail.get().getId().equals(organizerId));

            final int savedOrganizerId = organizerId;
            check("UserDao.findAll includes saved user",
                    userDao.findAll().stream().anyMatch(u -> savedOrganizerId == u.getId()));

            organizer.setName("Updated Lead " + suffix);
            check("UserDao.update returns true", userDao.update(organizer));
            check("UserDao.update persists new name",
                    userDao.findById(organizerId)
                            .map(u -> u.getName().equals("Updated Lead " + suffix))
                            .orElse(false));

            boolean duplicateRejected = false;
            try {
                userDao.save(new ClubLead("Dup Lead", organizer.getEmail(), "DUMMY_HASH_FOR_TEST"));
            } catch (DataAccessException e) {
                duplicateRejected = true;
            }
            check("UserDao.save rejects duplicate email", duplicateRejected);

            // 2. VenueDao CRUD
            Venue venue = venueDao.save(new SeminarHall("Test Hall " + suffix, 90));
            venueId = venue.getId();
            check("VenueDao.save assigns id and maps SeminarHall",
                    venueId != null && venue instanceof SeminarHall);

            Optional<Venue> foundVenue = venueDao.findById(venueId);
            check("VenueDao.findById returns saved venue",
                    foundVenue.isPresent() && foundVenue.get().getCapacity() == 90);

            final int savedVenueId = venueId;
            check("VenueDao.findAll includes saved venue",
                    venueDao.findAll().stream().anyMatch(v -> savedVenueId == v.getId()));

            venue.setCapacity(110);
            check("VenueDao.update returns true", venueDao.update(venue));
            check("VenueDao.update persists new capacity",
                    venueDao.findById(venueId).map(v -> v.getCapacity() == 110).orElse(false));

            // 3. EventDao CRUD + nullable description + findByOrganizer
            CampusEvent event = eventDao.save(new CampusEvent(
                    organizerId,
                    "Test Event " + suffix,
                    null,
                    50));
            eventId = event.getId();
            check("EventDao.save assigns id with nullable description",
                    eventId != null && event.getDescription() == null);

            Optional<CampusEvent> foundEvent = eventDao.findById(eventId);
            check("EventDao.findById preserves null description",
                    foundEvent.isPresent() && foundEvent.get().getDescription() == null);

            final int savedEventId = eventId;
            List<CampusEvent> orgEvents = eventDao.findByOrganizer(organizerId);
            check("EventDao.findByOrganizer returns created event",
                    orgEvents.stream().anyMatch(e -> savedEventId == e.getId()));

            check("EventDao.findAll includes saved event",
                    eventDao.findAll().stream().anyMatch(e -> savedEventId == e.getId()));

            event.setDescription("Updated description");
            check("EventDao.update returns true", eventDao.update(event));
            check("EventDao.update persists description",
                    eventDao.findById(eventId)
                            .map(e -> "Updated description".equals(e.getDescription()))
                            .orElse(false));

            // 4. BookingDao CRUD + created_at + nullable reviewed_by/remarks + extra queries
            LocalDateTime start = LocalDateTime.of(2026, 12, 15, 10, 0);
            LocalDateTime end = LocalDateTime.of(2026, 12, 15, 12, 0);
            Booking booking = bookingDao.save(new Booking(eventId, venueId, start, end));
            bookingId = booking.getId();
            check("BookingDao.save assigns id, createdAt, and nullable reviewedBy/remarks",
                    bookingId != null
                            && booking.getCreatedAt() != null
                            && booking.getReviewedBy() == null
                            && booking.getRemarks() == null);

            Optional<Booking> foundBooking = bookingDao.findById(bookingId);
            check("BookingDao.findById returns saved booking",
                    foundBooking.isPresent() && foundBooking.get().getStatus() == BookingStatus.PENDING);

            final int savedBookingId = bookingId;
            check("BookingDao.findAll includes saved booking",
                    bookingDao.findAll().stream().anyMatch(b -> savedBookingId == b.getId()));
            check("BookingDao.findByVenue returns saved booking",
                    bookingDao.findByVenue(venueId).stream().anyMatch(b -> savedBookingId == b.getId()));
            check("BookingDao.findByStatus returns saved booking",
                    bookingDao.findByStatus(BookingStatus.PENDING).stream()
                            .anyMatch(b -> savedBookingId == b.getId()));
            check("BookingDao.findByOrganizer (JOIN) returns saved booking",
                    bookingDao.findByOrganizer(organizerId).stream()
                            .anyMatch(b -> savedBookingId == b.getId()));

            booking.setStatus(BookingStatus.APPROVED);
            booking.setReviewedBy(reviewerId);
            booking.setRemarks("Approved in DaoCheck");
            check("BookingDao.update returns true", bookingDao.update(booking));
            Optional<Booking> updatedBooking = bookingDao.findById(bookingId);
            check("BookingDao.update persists status, reviewedBy, and remarks",
                    updatedBooking.isPresent()
                            && updatedBooking.get().getStatus() == BookingStatus.APPROVED
                            && reviewerId.equals(updatedBooking.get().getReviewedBy())
                            && "Approved in DaoCheck".equals(updatedBooking.get().getRemarks()));

            // 5. Delete checks in foreign-key-safe order
            check("BookingDao.delete returns true", bookingDao.delete(bookingId));
            bookingId = null;
            check("EventDao.delete returns true", eventDao.delete(eventId));
            eventId = null;
            check("VenueDao.delete returns true", venueDao.delete(venueId));
            venueId = null;
            check("UserDao.delete returns true for organizer", userDao.delete(organizerId));
            organizerId = null;
            check("UserDao.delete returns true for reviewer", userDao.delete(reviewerId));
            reviewerId = null;

        } catch (Exception e) {
            allPassed = false;
            System.out.println("FAIL: Unexpected exception during DaoCheck: " + e.getMessage());
            e.printStackTrace(System.out);
        } finally {
            // Foreign-key-safe cleanup of any remaining test records; one failure must not stop others.
            if (bookingId != null) {
                safeDelete("booking", bookingId, bookingDao::delete);
            }
            if (eventId != null) {
                safeDelete("event", eventId, eventDao::delete);
            }
            if (venueId != null) {
                safeDelete("venue", venueId, venueDao::delete);
            }
            if (organizerId != null) {
                safeDelete("organizer user", organizerId, userDao::delete);
            }
            if (reviewerId != null) {
                safeDelete("reviewer user", reviewerId, userDao::delete);
            }
            AbandonedConnectionCleanupThread.checkedShutdown();
        }

        if (!allPassed) {
            System.exit(1);
        }
    }

    private static void check(String label, boolean passed) {
        if (!passed) {
            allPassed = false;
        }
        System.out.println((passed ? "PASS" : "FAIL") + ": " + label);
    }

    @FunctionalInterface
    private interface DeleteOperation {
        boolean delete(int id) throws DataAccessException;
    }

    private static void safeDelete(String label, int id, DeleteOperation operation) {
        try {
            operation.delete(id);
        } catch (Exception e) {
            allPassed = false;
            System.err.println("Cleanup failed for " + label + " id=" + id + ": " + e.getMessage());
        }
    }
}
