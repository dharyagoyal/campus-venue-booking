package com.campusbooking.dao;

import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.Admin;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.Faculty;
import com.campusbooking.model.Role;
import com.campusbooking.model.User;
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
 * JDBC DAO for the {@code users} table.
 */
public class UserDao implements CrudDao<User> {

    @Override
    public User save(User user) throws DataAccessException {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null.");
        }
        String sql = "INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, user.getName());
            stmt.setString(2, user.getEmail());
            stmt.setString(3, user.getPasswordHash());
            stmt.setString(4, user.getRole().name());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    return createUser(generatedId, user.getName(), user.getEmail(),
                            user.getPasswordHash(), user.getRole());
                }
                throw new DataAccessException("Failed to retrieve generated id for saved user.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save user: " + user.getEmail(), e);
        }
    }

    @Override
    public Optional<User> findById(int id) throws DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            return findById(conn, id);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find user by id: " + id, e);
        }
    }

    /**
     * Finds a user by id using an existing connection (does not close or commit it).
     */
    public Optional<User> findById(Connection conn, int id) throws DataAccessException {
        String sql = "SELECT id, name, email, password_hash, role FROM users WHERE id = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find user by id: " + id, e);
        }
    }

    public Optional<User> findByEmail(String email) throws DataAccessException {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Email must not be blank.");
        }
        String sql = "SELECT id, name, email, password_hash, role FROM users WHERE email = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find user by email: " + email, e);
        }
    }

    @Override
    public List<User> findAll() throws DataAccessException {
        String sql = "SELECT id, name, email, password_hash, role FROM users ORDER BY id";
        List<User> users = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                users.add(mapRow(rs));
            }
            return users;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list users.", e);
        }
    }

    @Override
    public boolean update(User user) throws DataAccessException {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("Cannot update a user without a database id.");
        }
        String sql = "UPDATE users SET name = ?, email = ?, password_hash = ?, role = ? WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, user.getName());
            stmt.setString(2, user.getEmail());
            stmt.setString(3, user.getPasswordHash());
            stmt.setString(4, user.getRole().name());
            stmt.setInt(5, user.getId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to update user id: " + user.getId(), e);
        }
    }

    @Override
    public boolean delete(int id) throws DataAccessException {
        String sql = "DELETE FROM users WHERE id = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to delete user id: " + id, e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        String email = rs.getString("email");
        String passwordHash = rs.getString("password_hash");
        Role role = Role.valueOf(rs.getString("role"));
        return createUser(id, name, email, passwordHash, role);
    }

    private User createUser(int id, String name, String email, String passwordHash, Role role) {
        return switch (role) {
            case ADMIN -> new Admin(id, name, email, passwordHash);
            case CLUB_LEAD -> new ClubLead(id, name, email, passwordHash);
            case FACULTY -> new Faculty(id, name, email, passwordHash);
        };
    }
}
