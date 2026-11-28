package com.campusbooking.dao;

import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.util.DBConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the {@code events} table.
 */
public class EventDao implements CrudDao<CampusEvent> {

    @Override
    public CampusEvent save(CampusEvent event) throws DataAccessException {
        if (event == null) {
            throw new IllegalArgumentException("Event must not be null.");
        }
        String sql = "INSERT INTO events (organizer_id, title, description, expected_attendees) VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, event.getOrganizerId());
            stmt.setString(2, event.getTitle());
            if (event.getDescription() == null) {
                stmt.setNull(3, Types.VARCHAR);
            } else {
                stmt.setString(3, event.getDescription());
            }
            stmt.setInt(4, event.getExpectedAttendees());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return new CampusEvent(
                            generatedId,
                            event.getOrganizerId(),
                            event.getTitle(),
                            event.getDescription(),
                            event.getExpectedAttendees()
                    );
                }
                throw new DataAccessException("Failed to retrieve generated id for saved event.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save event: " + event.getTitle(), e);
        }
    }

    @Override
    public Optional<CampusEvent> findById(int id) throws DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find event by id: " + id, e);
        }
    }

    /**
     * Finds an event by id using an existing connection (does not close or commit it).
     */
    public Optional<CampusEvent> findById(Connection conn, int id) throws DataAccessException {
        String sql = "SELECT id, organizer_id, title, description, expected_attendees FROM events WHERE id = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find event by id: " + id, e);
        }
    }

    public List<CampusEvent> findByOrganizer(int organizerId) throws DataAccessException {
        String sql = "SELECT id, organizer_id, title, description, expected_attendees "
                + "FROM events WHERE organizer_id = ? ORDER BY id";
        List<CampusEvent> events = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, organizerId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    events.add(mapRow(rs));
                }
                return events;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find events for organizer id: " + organizerId, e);
        }
    }

    @Override
    public List<CampusEvent> findAll() throws DataAccessException {
        String sql = "SELECT id, organizer_id, title, description, expected_attendees FROM events ORDER BY id";
        List<CampusEvent> events = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                events.add(mapRow(rs));
            }
            return events;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list events.", e);
        }
    }

    @Override
    public boolean update(CampusEvent event) throws DataAccessException {
        if (event == null || event.getId() == null) {
            throw new IllegalArgumentException("Cannot update an event without a database id.");
        }
        String sql = "UPDATE events SET organizer_id = ?, title = ?, description = ?, expected_attendees = ? "
                + "WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, event.getOrganizerId());
            stmt.setString(2, event.getTitle());
            if (event.getDescription() == null) {
                stmt.setNull(3, Types.VARCHAR);
            } else {
                stmt.setString(3, event.getDescription());
            }
            stmt.setInt(4, event.getExpectedAttendees());
            stmt.setInt(5, event.getId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update event id: " + event.getId(), e);
        }
    }

    @Override
    public boolean delete(int id) throws DataAccessException {
        String sql = "DELETE FROM events WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete event id: " + id, e);
        }
    }

    private CampusEvent mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int organizerId = rs.getInt("organizer_id");
        String title = rs.getString("title");
        String description = rs.getString("description");
        int expectedAttendees = rs.getInt("expected_attendees");
        return new CampusEvent(id, organizerId, title, description, expectedAttendees);
    }
}
