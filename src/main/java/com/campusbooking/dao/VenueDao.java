package com.campusbooking.dao;

import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.Auditorium;
import com.campusbooking.model.Lab;
import com.campusbooking.model.SeminarHall;
import com.campusbooking.model.Venue;
import com.campusbooking.model.VenueType;
import com.campusbooking.util.DBConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC DAO for the {@code venues} table.
 */
public class VenueDao implements CrudDao<Venue> {

    @Override
    public Venue save(Venue venue) throws DataAccessException {
        if (venue == null) {
            throw new IllegalArgumentException("Venue must not be null.");
        }
        String sql = "INSERT INTO venues (name, type, capacity) VALUES (?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, venue.getName());
            stmt.setString(2, venue.getType().name());
            stmt.setInt(3, venue.getCapacity());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return createVenue(generatedId, venue.getName(), venue.getCapacity(), venue.getType());
                }
                throw new DataAccessException("Failed to retrieve generated id for saved venue.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save venue: " + venue.getName(), e);
        }
    }

    @Override
    public Optional<Venue> findById(int id) throws DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find venue by id: " + id, e);
        }
    }

    /**
     * Finds a venue by id using an existing connection (does not close or commit it).
     */
    public Optional<Venue> findById(Connection conn, int id) throws DataAccessException {
        return findByIdWithSql(conn, "SELECT id, name, type, capacity FROM venues WHERE id = ?", id);
    }

    /**
     * Locks and returns the venue row using {@code SELECT ... FOR UPDATE} on an existing connection.
     */
    public Optional<Venue> findByIdForUpdate(Connection conn, int id) throws DataAccessException {
        return findByIdWithSql(conn, "SELECT id, name, type, capacity FROM venues WHERE id = ? FOR UPDATE", id);
    }

    private Optional<Venue> findByIdWithSql(Connection conn, String sql, int id) throws DataAccessException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find venue by id: " + id, e);
        }
    }

    @Override
    public List<Venue> findAll() throws DataAccessException {
        String sql = "SELECT id, name, type, capacity FROM venues ORDER BY id";
        List<Venue> venues = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                venues.add(mapRow(rs));
            }
            return venues;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list venues.", e);
        }
    }

    @Override
    public boolean update(Venue venue) throws DataAccessException {
        if (venue == null || venue.getId() == null) {
            throw new IllegalArgumentException("Cannot update a venue without a database id.");
        }
        String sql = "UPDATE venues SET name = ?, type = ?, capacity = ? WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, venue.getName());
            stmt.setString(2, venue.getType().name());
            stmt.setInt(3, venue.getCapacity());
            stmt.setInt(4, venue.getId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update venue id: " + venue.getId(), e);
        }
    }

    @Override
    public boolean delete(int id) throws DataAccessException {
        String sql = "DELETE FROM venues WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete venue id: " + id, e);
        }
    }

    private Venue mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        VenueType type = VenueType.valueOf(rs.getString("type"));
        int capacity = rs.getInt("capacity");
        return createVenue(id, name, capacity, type);
    }

    private Venue createVenue(int id, String name, int capacity, VenueType type) {
        return switch (type) {
            case AUDITORIUM -> new Auditorium(id, name, capacity);
            case SEMINAR_HALL -> new SeminarHall(id, name, capacity);
            case LAB -> new Lab(id, name, capacity);
        };
    }
}
