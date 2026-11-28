package com.campusbooking.service;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.dao.EventDao;
import com.campusbooking.dao.UserDao;
import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.InvalidBookingException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.Role;
import com.campusbooking.model.User;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Business-rule and transaction coordinator for campus events.
 * Lock order: event -> booking (never locks a venue).
 */
public class EventService {

    private static final int MAX_TITLE_LENGTH = 150;

    private final UserDao userDao;
    private final EventDao eventDao;
    private final BookingDao bookingDao;

    public EventService() {
        this(new UserDao(), new EventDao(), new BookingDao());
    }

    public EventService(UserDao userDao, EventDao eventDao, BookingDao bookingDao) {
        this.userDao = userDao;
        this.eventDao = eventDao;
        this.bookingDao = bookingDao;
    }

    public CampusEvent createEvent(int actingUserId, String title, String description, int expectedAttendees)
            throws BookingException, DataAccessException {
        String validTitle = validateTitle(title);
        validateAttendees(expectedAttendees);

        return TransactionHelper.runInTransaction(conn -> {
            User user = loadActingUser(conn, actingUserId);
            if (user.getRole() != Role.CLUB_LEAD && user.getRole() != Role.FACULTY) {
                throw new UnauthorizedActionException("Only CLUB_LEAD or FACULTY users can create events.");
            }
            CampusEvent event = new CampusEvent(actingUserId, validTitle, description, expectedAttendees);
            return eventDao.save(conn, event);
        });
    }

    public CampusEvent updateEvent(
            int actingUserId, int eventId, String title, String description, int expectedAttendees)
            throws BookingException, DataAccessException {
        String validTitle = validateTitle(title);
        validateAttendees(expectedAttendees);

        return TransactionHelper.runInTransaction(conn -> {
            loadActingUser(conn, actingUserId);

            // Lock event row first (never lock a venue here).
            CampusEvent lockedEvent = eventDao.findByIdForUpdate(conn, eventId)
                    .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

            if (lockedEvent.getOrganizerId() != actingUserId) {
                throw new UnauthorizedActionException("Only the event organizer can update this event.");
            }

            List<Booking> bookings = bookingDao.findByEvent(conn, eventId);
            LocalDateTime now = LocalDateTime.now();
            for (Booking booking : bookings) {
                boolean activeStatus = booking.getStatus() == BookingStatus.PENDING
                        || booking.getStatus() == BookingStatus.APPROVED;
                if (activeStatus && booking.getEndTime().isAfter(now)) {
                    throw new InvalidBookingException(
                            "Cannot edit this event while it has an active future booking. "
                                    + "Please cancel the booking first if cancellation is still allowed.");
                }
            }

            // Organizer id is preserved from the locked event.
            CampusEvent updated = new CampusEvent(
                    eventId, lockedEvent.getOrganizerId(), validTitle, description, expectedAttendees);
            eventDao.update(conn, updated);
            return updated;
        });
    }

    public void deleteEvent(int actingUserId, int eventId)
            throws BookingException, DataAccessException {
        TransactionHelper.runInTransaction(conn -> {
            loadActingUser(conn, actingUserId);

            // Lock event row before checking booking history.
            CampusEvent lockedEvent = eventDao.findByIdForUpdate(conn, eventId)
                    .orElseThrow(() -> new InvalidBookingException("Event not found: id=" + eventId));

            if (lockedEvent.getOrganizerId() != actingUserId) {
                throw new UnauthorizedActionException("Only the event organizer can delete this event.");
            }

            if (!bookingDao.findByEvent(conn, eventId).isEmpty()) {
                throw new InvalidBookingException(
                        "Cannot delete event because it has existing booking history.");
            }

            eventDao.delete(conn, eventId);
            return null;
        });
    }

    private User loadActingUser(Connection conn, int actingUserId)
            throws UnauthorizedActionException, DataAccessException {
        return userDao.findById(conn, actingUserId)
                .orElseThrow(() -> new UnauthorizedActionException("User not found: id=" + actingUserId));
    }

    private static String validateTitle(String title) throws InvalidBookingException {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidBookingException("Event title must not be blank.");
        }
        String trimmed = title.trim();
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            throw new InvalidBookingException(
                    "Event title must not exceed " + MAX_TITLE_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static void validateAttendees(int expectedAttendees) throws InvalidBookingException {
        if (expectedAttendees <= 0) {
            throw new InvalidBookingException("Expected attendees must be positive.");
        }
    }
}
