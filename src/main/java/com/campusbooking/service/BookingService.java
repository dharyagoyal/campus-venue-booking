package com.campusbooking.service;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.dao.EventDao;
import com.campusbooking.dao.UserDao;
import com.campusbooking.dao.VenueDao;
import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.CapacityExceededException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.InvalidBookingException;
import com.campusbooking.exception.SlotClashException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingDetails;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.Role;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business-rule and transaction coordinator for venue bookings.
 * All transactional methods follow the strict lock order: venue -> event -> booking.
 */
public class BookingService {

    private static final int MAX_REMARKS_LENGTH = 255;

    private final UserDao userDao;
    private final VenueDao venueDao;
    private final EventDao eventDao;
    private final BookingDao bookingDao;

    public BookingService() {
        this(new UserDao(), new VenueDao(), new EventDao(), new BookingDao());
    }

    public BookingService(UserDao userDao, VenueDao venueDao, EventDao eventDao, BookingDao bookingDao) {
        this.userDao = userDao;
        this.venueDao = venueDao;
        this.eventDao = eventDao;
        this.bookingDao = bookingDao;
    }

    /**
     * Returns all bookings with event, organizer, and venue details for ADMIN users.
     * Uses HashMaps so each table is queried at most once instead of once per row.
     */
    public List<BookingDetails> getAllBookingsForAdmin(int actingUserId)
            throws BookingException, DataAccessException {
        User admin = userDao.findById(actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));
        if (!admin.canApproveBookings()) {
            throw new UnauthorizedActionException("Only ADMIN users can view all bookings.");
        }

        List<Booking> bookings = bookingDao.findAll();
        Map<Integer, CampusEvent> eventsById = indexEvents(eventDao.findAll());
        Map<Integer, User> usersById = indexUsers(userDao.findAll());
        Map<Integer, Venue> venuesById = indexVenues(venueDao.findAll());

        return assembleDetails(bookings, eventsById, usersById, venuesById);
    }

    /**
     * Returns bookings belonging to the acting CLUB_LEAD or FACULTY organizer.
     */
    public List<BookingDetails> getBookingsForOrganizer(int actingUserId)
            throws BookingException, DataAccessException {
        User organizer = userDao.findById(actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));
        if (organizer.getRole() != Role.CLUB_LEAD && organizer.getRole() != Role.FACULTY) {
            throw new UnauthorizedActionException("Only CLUB_LEAD or FACULTY users can view their bookings.");
        }

        List<Booking> bookings = bookingDao.findByOrganizer(actingUserId);
        Map<Integer, CampusEvent> eventsById = indexEvents(eventDao.findByOrganizer(actingUserId));
        Map<Integer, User> usersById = Map.of(organizer.getId(), organizer);
        Map<Integer, Venue> venuesById = indexVenues(venueDao.findAll());

        return assembleDetails(bookings, eventsById, usersById, venuesById);
    }

    /**
     * Creates a new PENDING booking request inside a READ_COMMITTED transaction.
     * Lock order: venue -> event.
     */
    public Booking requestBooking(
            int actingUserId,
            int eventId,
            int venueId,
            LocalDateTime startTime,
            LocalDateTime endTime) throws BookingException, DataAccessException {

        if (startTime == null || endTime == null) {
            throw new InvalidBookingException("Booking start time and end time are required.");
        }
        LocalDateTime start = startTime.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime end = endTime.truncatedTo(ChronoUnit.MINUTES);

        if (!end.isAfter(start)) {
            throw new InvalidBookingException("Booking end time must be strictly after start time.");
        }
        if (!start.isAfter(LocalDateTime.now())) {
            throw new InvalidBookingException("Booking start time must be in the future.");
        }

        return TransactionHelper.runInTransaction(conn -> {
            User actingUser = userDao.findById(conn, actingUserId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));

            if (actingUser.getRole() != Role.CLUB_LEAD && actingUser.getRole() != Role.FACULTY) {
                throw new UnauthorizedActionException("Only CLUB_LEAD or FACULTY users can request bookings.");
            }

            // Lock order: venue -> event
            Venue lockedVenue = venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            CampusEvent lockedEvent = eventDao.findByIdForUpdate(conn, eventId)
                    .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

            if (lockedEvent.getOrganizerId() != actingUserId) {
                throw new UnauthorizedActionException("You can only request bookings for your own events.");
            }

            if (!lockedVenue.canAccommodate(lockedEvent.getExpectedAttendees())) {
                throw new CapacityExceededException(
                        "Venue '" + lockedVenue.getName() + "' (capacity " + lockedVenue.getCapacity()
                                + ") cannot accommodate " + lockedEvent.getExpectedAttendees() + " attendees.");
            }

            List<Booking> approvedBookings =
                    bookingDao.findByVenueAndStatus(conn, venueId, BookingStatus.APPROVED);
            for (Booking approved : approvedBookings) {
                if (approved.overlaps(start, end)) {
                    throw new SlotClashException(
                            "Venue '" + lockedVenue.getName() + "' already has an APPROVED booking overlapping "
                                    + start + " to " + end + ".");
                }
            }

            return bookingDao.save(conn, new Booking(eventId, venueId, start, end));
        });
    }

    /**
     * Approves a PENDING booking inside a READ_COMMITTED transaction.
     * Lock order: venue -> event -> booking.
     */
    public Booking approve(int adminId, int bookingId, String remarks)
            throws BookingException, DataAccessException {
        String normalizedRemarks = normalizeOptionalRemarks(remarks);

        return TransactionHelper.runInTransaction(conn -> {
            User admin = userDao.findById(conn, adminId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + adminId));
            if (!admin.canApproveBookings()) {
                throw new UnauthorizedActionException("Only ADMIN users can approve bookings.");
            }

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();
            int eventId = initialBooking.getEventId();

            // Lock order: venue -> event -> booking
            Venue lockedVenue = venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            CampusEvent lockedEvent = eventDao.findByIdForUpdate(conn, eventId)
                    .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

            Booking lockedBooking = bookingDao.findByIdForUpdate(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));

            if (lockedBooking.getVenueId() != venueId || lockedBooking.getEventId() != eventId) {
                throw new InvalidBookingException("Booking references changed concurrently.");
            }
            if (lockedBooking.getStatus() != BookingStatus.PENDING) {
                throw new InvalidBookingException(
                        "Only PENDING bookings can be approved (current status: " + lockedBooking.getStatus() + ").");
            }
            if (!lockedBooking.getStartTime().isAfter(LocalDateTime.now())) {
                throw new InvalidBookingException("Cannot approve a booking whose start time is not in the future.");
            }

            if (!lockedVenue.canAccommodate(lockedEvent.getExpectedAttendees())) {
                throw new CapacityExceededException(
                        "Venue '" + lockedVenue.getName() + "' (capacity " + lockedVenue.getCapacity()
                                + ") cannot accommodate " + lockedEvent.getExpectedAttendees() + " attendees.");
            }

            List<Booking> approvedBookings =
                    bookingDao.findByVenueAndStatus(conn, venueId, BookingStatus.APPROVED);
            for (Booking approved : approvedBookings) {
                if (!approved.getId().equals(bookingId)
                        && approved.overlaps(lockedBooking.getStartTime(), lockedBooking.getEndTime())) {
                    throw new SlotClashException(
                            "Venue '" + lockedVenue.getName() + "' already has an APPROVED booking overlapping "
                                    + lockedBooking.getStartTime() + " to " + lockedBooking.getEndTime() + ".");
                }
            }

            lockedBooking.setStatus(BookingStatus.APPROVED);
            lockedBooking.setReviewedBy(adminId);
            lockedBooking.setRemarks(normalizedRemarks);
            bookingDao.update(conn, lockedBooking);
            return lockedBooking;
        });
    }

    /**
     * Rejects a PENDING booking inside a READ_COMMITTED transaction.
     * Lock order: venue -> booking (skipping event).
     */
    public Booking reject(int adminId, int bookingId, String remarks)
            throws BookingException, DataAccessException {
        if (remarks == null || remarks.trim().isEmpty()) {
            throw new InvalidBookingException("Remarks are required when rejecting a booking.");
        }
        String trimmedRemarks = remarks.trim();
        if (trimmedRemarks.length() > MAX_REMARKS_LENGTH) {
            throw new InvalidBookingException(
                    "Remarks must not exceed " + MAX_REMARKS_LENGTH + " characters.");
        }

        return TransactionHelper.runInTransaction(conn -> {
            User admin = userDao.findById(conn, adminId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + adminId));
            if (!admin.canApproveBookings()) {
                throw new UnauthorizedActionException("Only ADMIN users can reject bookings.");
            }

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();

            // Lock order: venue -> booking
            venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            Booking lockedBooking = bookingDao.findByIdForUpdate(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));

            if (lockedBooking.getVenueId() != venueId) {
                throw new InvalidBookingException("Booking venue changed concurrently.");
            }
            if (lockedBooking.getStatus() != BookingStatus.PENDING) {
                throw new InvalidBookingException(
                        "Only PENDING bookings can be rejected (current status: " + lockedBooking.getStatus() + ").");
            }

            lockedBooking.setStatus(BookingStatus.REJECTED);
            lockedBooking.setReviewedBy(adminId);
            lockedBooking.setRemarks(trimmedRemarks);
            bookingDao.update(conn, lockedBooking);
            return lockedBooking;
        });
    }

    /**
     * Cancels a PENDING or APPROVED booking by its event organizer before the start time.
     * Lock order: venue -> event -> booking.
     */
    public Booking cancel(int actingUserId, int bookingId)
            throws BookingException, DataAccessException {
        return TransactionHelper.runInTransaction(conn -> {
            userDao.findById(conn, actingUserId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();
            int eventId = initialBooking.getEventId();

            // Lock order: venue -> event -> booking
            venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            CampusEvent lockedEvent = eventDao.findByIdForUpdate(conn, eventId)
                    .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

            Booking lockedBooking = bookingDao.findByIdForUpdate(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));

            if (lockedBooking.getVenueId() != venueId || lockedBooking.getEventId() != eventId) {
                throw new InvalidBookingException("Booking references changed concurrently.");
            }
            if (lockedEvent.getOrganizerId() != actingUserId) {
                throw new UnauthorizedActionException("Only the event organizer can cancel this booking.");
            }
            if (lockedBooking.getStatus() != BookingStatus.PENDING
                    && lockedBooking.getStatus() != BookingStatus.APPROVED) {
                throw new InvalidBookingException(
                        "Only PENDING or APPROVED bookings can be cancelled (current status: "
                                + lockedBooking.getStatus() + ").");
            }
            if (!lockedBooking.getStartTime().isAfter(LocalDateTime.now())) {
                throw new InvalidBookingException("Cannot cancel a booking that has already started.");
            }

            lockedBooking.setStatus(BookingStatus.CANCELLED);
            bookingDao.update(conn, lockedBooking);
            return lockedBooking;
        });
    }

    private static String normalizeOptionalRemarks(String remarks) throws InvalidBookingException {
        if (remarks == null || remarks.trim().isEmpty()) {
            return null;
        }
        String trimmed = remarks.trim();
        if (trimmed.length() > MAX_REMARKS_LENGTH) {
            throw new InvalidBookingException(
                    "Remarks must not exceed " + MAX_REMARKS_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static Map<Integer, CampusEvent> indexEvents(List<CampusEvent> events) {
        Map<Integer, CampusEvent> map = new HashMap<>();
        for (CampusEvent event : events) {
            map.put(event.getId(), event);
        }
        return map;
    }

    private static Map<Integer, User> indexUsers(List<User> users) {
        Map<Integer, User> map = new HashMap<>();
        for (User user : users) {
            map.put(user.getId(), user);
        }
        return map;
    }

    private static Map<Integer, Venue> indexVenues(List<Venue> venues) {
        Map<Integer, Venue> map = new HashMap<>();
        for (Venue venue : venues) {
            map.put(venue.getId(), venue);
        }
        return map;
    }

    private static List<BookingDetails> assembleDetails(
            List<Booking> bookings,
            Map<Integer, CampusEvent> eventsById,
            Map<Integer, User> usersById,
            Map<Integer, Venue> venuesById) {
        List<BookingDetails> details = new ArrayList<>();
        for (Booking booking : bookings) {
            CampusEvent event = eventsById.get(booking.getEventId());
            Venue venue = venuesById.get(booking.getVenueId());
            User organizer = event != null ? usersById.get(event.getOrganizerId()) : null;

            String eventTitle = event != null ? event.getTitle() : "Unknown Event";
            String organizerName = organizer != null ? organizer.getName() : "Unknown";
            String venueName = venue != null ? venue.getName() : "Unknown Venue";
            int attendees = event != null ? event.getExpectedAttendees() : 0;

            details.add(new BookingDetails(booking, eventTitle, organizerName, venueName, attendees));
        }
        return details;
    }
}
