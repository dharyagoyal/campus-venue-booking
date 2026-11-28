package com.campusbooking.dao;

import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.util.DBConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the {@code bookings} table.
 */
public class BookingDao implements CrudDao<Booking> {

    private static final String SELECT_COLUMNS =
            "id, event_id, venue_id, start_time, end_time, status, reviewed_by, remarks, created_at";

    @Override
    public Booking save(Booking booking) throws DataAccessException {
        if (booking == null) {
            throw new IllegalArgumentException("Booking must not be null.");
        }
        String sql = "INSERT INTO bookings (event_id, venue_id, start_time, end_time, status, reviewed_by, remarks) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, booking.getEventId());
            stmt.setInt(2, booking.getVenueId());
            stmt.setTimestamp(3, Timestamp.valueOf(booking.getStartTime()));
            stmt.setTimestamp(4, Timestamp.valueOf(booking.getEndTime()));
            stmt.setString(5, booking.getStatus().name());
            setNullableInt(stmt, 6, booking.getReviewedBy());
            setNullableString(stmt, 7, booking.getRemarks());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return findById(conn, generatedId)
                            .orElseThrow(() -> new DataAccessException(
                                    "Saved booking not found after insert: id=" + generatedId));
                }
                throw new DataAccessException("Failed to retrieve generated id for saved booking.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save booking for event id: " + booking.getEventId(), e);
        }
    }

    @Override
    public Optional<Booking> findById(int id) throws DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find booking by id: " + id, e);
        }
    }

    private Optional<Booking> findById(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM bookings WHERE id = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    @Override
    public List<Booking> findAll() throws DataAccessException {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM bookings ORDER BY id";
        List<Booking> bookings = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                bookings.add(mapRow(rs));
            }
            return bookings;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list bookings.", e);
        }
    }

    public List<Booking> findByVenue(int venueId) throws DataAccessException {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM bookings WHERE venue_id = ? ORDER BY start_time";
        List<Booking> bookings = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, venueId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    bookings.add(mapRow(rs));
                }
                return bookings;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find bookings for venue id: " + venueId, e);
        }
    }

    public List<Booking> findByStatus(BookingStatus status) throws DataAccessException {
        if (status == null) {
            throw new IllegalArgumentException("Booking status must not be null.");
        }
        String sql = "SELECT " + SELECT_COLUMNS + " FROM bookings WHERE status = ? ORDER BY start_time";
        List<Booking> bookings = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status.name());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    bookings.add(mapRow(rs));
                }
                return bookings;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find bookings with status: " + status, e);
        }
    }

    public List<Booking> findByOrganizer(int organizerId) throws DataAccessException {
        String sql = "SELECT b.id, b.event_id, b.venue_id, b.start_time, b.end_time, "
                + "b.status, b.reviewed_by, b.remarks, b.created_at "
                + "FROM bookings b "
                + "JOIN events e ON b.event_id = e.id "
                + "WHERE e.organizer_id = ? "
                + "ORDER BY b.start_time";
        List<Booking> bookings = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    bookings.add(mapRow(rs));
                }
                return bookings;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find bookings for organizer id: " + organizerId, e);
        }
    }

    @Override
    public boolean update(Booking booking) throws DataAccessException {
        if (booking == null || booking.getId() == null) {
            throw new IllegalArgumentException("Cannot update a booking without a database id.");
        }
        String sql = "UPDATE bookings SET event_id = ?, venue_id = ?, start_time = ?, end_time = ?, "
                + "status = ?, reviewed_by = ?, remarks = ? WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, booking.getEventId());
            stmt.setInt(2, booking.getVenueId());
            stmt.setTimestamp(3, Timestamp.valueOf(booking.getStartTime()));
            stmt.setTimestamp(4, Timestamp.valueOf(booking.getEndTime()));
            stmt.setString(5, booking.getStatus().name());
            setNullableInt(stmt, 6, booking.getReviewedBy());
            setNullableString(stmt, 7, booking.getRemarks());
            stmt.setInt(8, booking.getId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update booking id: " + booking.getId(), e);
        }
    }

    @Override
    public boolean delete(int id) throws DataAccessException {
        String sql = "DELETE FROM bookings WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete booking id: " + id, e);
        }
    }

    private Booking mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int eventId = rs.getInt("event_id");
        int venueId = rs.getInt("venue_id");
        LocalDateTime startTime = rs.getTimestamp("start_time").toLocalDateTime();
        LocalDateTime endTime = rs.getTimestamp("end_time").toLocalDateTime();
        BookingStatus status = BookingStatus.valueOf(rs.getString("status"));

        int reviewedByInt = rs.getInt("reviewed_by");
        Integer reviewedBy = rs.wasNull() ? null : reviewedByInt;

        String remarks = rs.getString("remarks");
        LocalDateTime createdAt = rs.getTimestamp("created_at").toLocalDateTime();

        return new Booking(id, eventId, venueId, startTime, endTime, status, reviewedBy, remarks, createdAt);
    }

    private static void setNullableInt(PreparedStatement stmt, int index, Integer value) throws SQLException {
        if (value == null) {
            stmt.setNull(index, Types.INTEGER);
        } else {
            stmt.setInt(index, value);
        }
    }

    private static void setNullableString(PreparedStatement stmt, int index, String value) throws SQLException {
        if (value == null) {
            stmt.setNull(index, Types.VARCHAR);
        } else {
            stmt.setString(index, value);
        }
    }
}
