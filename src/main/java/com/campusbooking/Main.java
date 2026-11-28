package com.campusbooking;

import com.campusbooking.util.DBConnection;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Phase 1 entry point that verifies the MySQL connection and prints the venue count.
 */
public class Main {

    public static void main(String[] args) {
        String sql = "SELECT COUNT(*) FROM venues";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            System.out.println("Connected to campus_booking database successfully.");
            if (rs.next()) {
                int venueCount = rs.getInt(1);
                System.out.println("Number of venues: " + venueCount);
            }
        } catch (SQLException e) {
            System.err.println("Database check failed: " + e.getMessage());
            System.err.println("Verify that MySQL 8 is running, schema.sql/seed.sql are loaded, and db.properties is configured.");
        } finally {
            // Stop MySQL's background cleanup thread so the JVM exits cleanly after this CLI check.
            // TODO: Move this to application exit once we add the Swing UI.
            AbandonedConnectionCleanupThread.checkedShutdown();
        }
    }
}
