package com.campusbooking.service;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.dao.UserDao;
import com.campusbooking.dao.VenueDao;
import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.CapacityExceededException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.InvalidBookingException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.Auditorium;
import com.campusbooking.model.Lab;
import com.campusbooking.model.SeminarHall;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.campusbooking.model.VenueType;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Business-rule and transaction coordinator for managing campus venues.
 * Lock order: venue -> booking (skipping event).
 */
public class VenueService {

    private static final int MAX_NAME_LENGTH = 100;

    private final UserDao userDao;
    private final VenueDao venueDao;
    private final BookingDao bookingDao;

    public VenueService() {
        this(new UserDao(), new VenueDao(), new BookingDao());
    }

    public VenueService(UserDao userDao, VenueDao venueDao, BookingDao bookingDao) {
        this.userDao = userDao;
        this.venueDao = venueDao;
        this.bookingDao = bookingDao;
    }

    /**
     * Returns all venues for any authenticated user.
     */
    public List<Venue> listVenues(int actingUserId) throws BookingException, DataAccessException {
        userDao.findById(actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));
        return venueDao.findAll();
    }

    public Venue createVenue(int actingUserId, String name, VenueType type, int capacity)
            throws BookingException, DataAccessException {
        String validName = validateName(name);
        validateTypeAndCapacity(type, capacity);

        return TransactionHelper.runInTransaction(conn -> {
            requireAdmin(conn, actingUserId);

            if (venueDao.findByName(conn, validName).isPresent()) {
                throw new InvalidBookingException("A venue named '" + validName + "' already exists.");
            }

            Venue venue = buildVenue(null, validName, type, capacity);
            return venueDao.save(conn, venue);
        });
    }

    public Venue updateVenue(int actingUserId, int venueId, String name, VenueType type, int capacity)
            throws BookingException, DataAccessException {
        String validName = validateName(name);
        validateTypeAndCapacity(type, capacity);

        return TransactionHelper.runInTransaction(conn -> {
            requireAdmin(conn, actingUserId);

            // Lock venue row first.
            Venue lockedVenue = venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            Optional<Venue> existingWithName = venueDao.findByName(conn, validName);
            if (existingWithName.isPresent() && !existingWithName.get().getId().equals(venueId)) {
                throw new InvalidBookingException("Another venue named '" + validName + "' already exists.");
            }

            int[] stats = bookingDao.getActiveFutureBookingStatsForVenue(conn, venueId, LocalDateTime.now());
            int activeFutureCount = stats[0];
            int maxAttendees = stats[1];

            if (activeFutureCount > 0 && type != lockedVenue.getType()) {
                throw new InvalidBookingException(
                        "Cannot change venue type while PENDING or APPROVED future bookings exist.");
            }
            if (activeFutureCount > 0 && capacity < maxAttendees) {
                throw new CapacityExceededException(
                        "Cannot reduce venue capacity to " + capacity
                                + " because an active future booking expects " + maxAttendees + " attendees.");
            }

            Venue updated = buildVenue(venueId, validName, type, capacity);
            venueDao.update(conn, updated);
            return updated;
        });
    }

    public void deleteVenue(int actingUserId, int venueId)
            throws BookingException, DataAccessException {
        TransactionHelper.runInTransaction(conn -> {
            requireAdmin(conn, actingUserId);

            // Lock venue row before checking booking history.
            venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            if (!bookingDao.findByVenue(conn, venueId).isEmpty()) {
                throw new InvalidBookingException(
                        "Cannot delete venue because it has existing booking history.");
            }

            venueDao.delete(conn, venueId);
            return null;
        });
    }

    private void requireAdmin(Connection conn, int actingUserId)
            throws UnauthorizedActionException, DataAccessException {
        User user = userDao.findById(conn, actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));
        if (!user.canManageVenues()) {
            throw new UnauthorizedActionException("Only ADMIN users can manage venues.");
        }
    }

    private static String validateName(String name) throws InvalidBookingException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidBookingException("Venue name must not be blank.");
        }
        String trimmed = name.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidBookingException(
                    "Venue name must not exceed " + MAX_NAME_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static void validateTypeAndCapacity(VenueType type, int capacity) throws InvalidBookingException {
        if (type == null) {
            throw new InvalidBookingException("Venue type is required.");
        }
        if (capacity <= 0) {
            throw new InvalidBookingException("Venue capacity must be positive.");
        }
    }

    private static Venue buildVenue(Integer id, String name, VenueType type, int capacity) {
        return switch (type) {
            case AUDITORIUM -> id == null ? new Auditorium(name, capacity) : new Auditorium(id, name, capacity);
            case SEMINAR_HALL -> id == null ? new SeminarHall(name, capacity) : new SeminarHall(id, name, capacity);
            case LAB -> id == null ? new Lab(name, capacity) : new Lab(id, name, capacity);
        };
    }
}
