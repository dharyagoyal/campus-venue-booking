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
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.Role;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.campusbooking.util.DBConnection;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Business-rule and transaction coordinator for venue bookings.
 */
public class BookingService {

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
     * Creates a new PENDING booking request after checking role, ownership, time, capacity, and clashes.
     * Overlapping PENDING requests are allowed; only APPROVED bookings cause a clash.
     */
    public Booking requestBooking(
            int actingUserId,
            int eventId,
            int venueId,
            LocalDateTime startTime,
            LocalDateTime endTime) throws BookingException, DataAccessException {

        User actingUser = userDao.findById(actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));

        if (actingUser.getRole() != Role.CLUB_LEAD && actingUser.getRole() != Role.FACULTY) {
            throw new UnauthorizedActionException("Only CLUB_LEAD or FACULTY users can request bookings.");
        }

        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new InvalidBookingException("Booking end time must be strictly after start time.");
        }
        if (!startTime.isAfter(LocalDateTime.now())) {
            throw new InvalidBookingException("Booking start time must be in the future.");
        }

        CampusEvent event = eventDao.findById(eventId)
                .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

        if (event.getOrganizerId() != actingUserId) {
            throw new UnauthorizedActionException("You can only request bookings for your own events.");
        }

        Venue venue = venueDao.findById(venueId)
                .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

        if (!venue.canAccommodate(event.getExpectedAttendees())) {
            throw new CapacityExceededException(
                    "Venue '" + venue.getName() + "' (capacity " + venue.getCapacity()
                            + ") cannot accommodate " + event.getExpectedAttendees() + " attendees.");
        }

        List<Booking> existingBookings = bookingDao.findByVenue(venueId);
        for (Booking existing : existingBookings) {
            if (existing.getStatus() == BookingStatus.APPROVED && existing.overlaps(startTime, endTime)) {
                throw new SlotClashException(
                        "Venue '" + venue.getName() + "' already has an APPROVED booking overlapping "
                                + startTime + " to " + endTime + ".");
            }
        }

        return bookingDao.save(new Booking(eventId, venueId, startTime, endTime));
    }

    /**
     * Approves a PENDING booking inside a READ_COMMITTED transaction, locking venue then booking.
     */
    public Booking approve(int adminId, int bookingId, String remarks)
            throws BookingException, DataAccessException {
        return runInTransaction(conn -> {
            User admin = userDao.findById(conn, adminId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + adminId));
            if (!admin.canApproveBookings()) {
                throw new UnauthorizedActionException("Only ADMIN users can approve bookings.");
            }

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();

            Venue lockedVenue = venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            Booking lockedBooking = bookingDao.findByIdForUpdate(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));

            if (lockedBooking.getVenueId() != venueId) {
                throw new InvalidBookingException("Booking venue changed concurrently.");
            }
            if (lockedBooking.getStatus() != BookingStatus.PENDING) {
                throw new InvalidBookingException(
                        "Only PENDING bookings can be approved (current status: " + lockedBooking.getStatus() + ").");
            }
            if (!lockedBooking.getStartTime().isAfter(LocalDateTime.now())) {
                throw new InvalidBookingException("Cannot approve a booking whose start time is not in the future.");
            }

            CampusEvent event = eventDao.findById(conn, lockedBooking.getEventId())
                    .orElseThrow(() -> new InvalidBookingException(
                            "Event not found: id=" + lockedBooking.getEventId()));

            if (!lockedVenue.canAccommodate(event.getExpectedAttendees())) {
                throw new CapacityExceededException(
                        "Venue '" + lockedVenue.getName() + "' (capacity " + lockedVenue.getCapacity()
                                + ") cannot accommodate " + event.getExpectedAttendees() + " attendees.");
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
            lockedBooking.setRemarks(remarks);
            bookingDao.update(conn, lockedBooking);
            return lockedBooking;
        });
    }

    /**
     * Rejects a PENDING booking inside a READ_COMMITTED transaction, locking venue then booking.
     */
    public Booking reject(int adminId, int bookingId, String remarks)
            throws BookingException, DataAccessException {
        if (remarks == null || remarks.trim().isEmpty()) {
            throw new InvalidBookingException("Remarks are required when rejecting a booking.");
        }
        String trimmedRemarks = remarks.trim();

        return runInTransaction(conn -> {
            User admin = userDao.findById(conn, adminId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + adminId));
            if (!admin.canApproveBookings()) {
                throw new UnauthorizedActionException("Only ADMIN users can reject bookings.");
            }

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();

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
     */
    public Booking cancel(int actingUserId, int bookingId)
            throws BookingException, DataAccessException {
        return runInTransaction(conn -> {
            userDao.findById(conn, actingUserId)
                    .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));

            Booking initialBooking = bookingDao.findById(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));
            int venueId = initialBooking.getVenueId();

            venueDao.findByIdForUpdate(conn, venueId)
                    .orElseThrow(() -> new InvalidBookingException("Venue not found: id=" + venueId));

            Booking lockedBooking = bookingDao.findByIdForUpdate(conn, bookingId)
                    .orElseThrow(() -> new InvalidBookingException("Booking not found: id=" + bookingId));

            if (lockedBooking.getVenueId() != venueId) {
                throw new InvalidBookingException("Booking venue changed concurrently.");
            }

            CampusEvent event = eventDao.findById(conn, lockedBooking.getEventId())
                    .orElseThrow(() -> new InvalidBookingException(
                            "Event not found: id=" + lockedBooking.getEventId()));

            if (event.getOrganizerId() != actingUserId) {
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

    @FunctionalInterface
    private interface TransactionWork<T> {
        T execute(Connection conn) throws BookingException, DataAccessException;
    }

    private <T> T runInTransaction(TransactionWork<T> work) throws BookingException, DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (BookingException | DataAccessException | RuntimeException | Error ex) {
                rollbackQuietly(conn, ex);
                if (ex instanceof DataAccessException dae) {
                    throw enhanceLockErrorIfNeeded(dae);
                }
                throw ex;
            }
        } catch (SQLException e) {
            throw enhanceLockErrorIfNeeded(new DataAccessException("Transaction failed: " + e.getMessage(), e));
        }
    }

    private static void rollbackQuietly(Connection conn, Throwable original) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
        }
    }

    private static DataAccessException enhanceLockErrorIfNeeded(DataAccessException dae) {
        Throwable cause = dae.getCause();
        while (cause != null) {
            if (cause instanceof SQLException sqlEx) {
                int code = sqlEx.getErrorCode();
                String state = sqlEx.getSQLState();
                if (code == 1205) {
                    return new DataAccessException(
                            "Database lock timeout while processing booking transaction. Please retry.", sqlEx);
                }
                if (code == 1213 || "40001".equals(state)) {
                    return new DataAccessException(
                            "Database deadlock detected while processing booking transaction. Please retry.", sqlEx);
                }
            }
            cause = cause.getCause();
        }
        return dae;
    }
}
