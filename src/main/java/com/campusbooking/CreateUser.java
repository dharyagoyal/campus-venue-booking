package com.campusbooking;

import com.campusbooking.dao.UserDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.Admin;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.Faculty;
import com.campusbooking.model.Role;
import com.campusbooking.model.User;
import com.campusbooking.util.PasswordUtil;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.io.Console;
import java.util.Arrays;
import java.util.Locale;

/**
 * Terminal utility for creating ADMIN, CLUB_LEAD, or FACULTY accounts with hidden password input.
 */
public class CreateUser {

    private static final int MIN_PASSWORD_LENGTH = 8;

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.err.println("Error: Interactive console is unavailable, so hidden password input cannot be used.");
            System.err.println("Please run this tool directly from a terminal (for example: mvn compile exec:java -Dexec.mainClass=com.campusbooking.CreateUser).");
            AbandonedConnectionCleanupThread.checkedShutdown();
            System.exit(1);
            return;
        }

        char[] password = null;
        char[] confirm = null;
        boolean success = false;

        try {
            System.out.println("=== Create Campus Booking User ===");
            String name = promptNonBlank(console, "Full name: ");
            String email = promptEmail(console);
            Role role = promptRole(console);

            password = console.readPassword("Password (min %d characters): ", MIN_PASSWORD_LENGTH);
            if (password == null || password.length < MIN_PASSWORD_LENGTH) {
                System.err.println("Error: Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
                return;
            }

            confirm = console.readPassword("Confirm password: ");
            if (confirm == null || !Arrays.equals(password, confirm)) {
                System.err.println("Error: Passwords do not match.");
                return;
            }

            UserDao userDao = new UserDao();
            if (userDao.findByEmail(email).isPresent()) {
                System.err.println("Error: An account with email '" + email + "' already exists.");
                return;
            }

            String passwordHash = PasswordUtil.hash(password);
            User newUser = switch (role) {
                case ADMIN -> new Admin(name, email, passwordHash);
                case CLUB_LEAD -> new ClubLead(name, email, passwordHash);
                case FACULTY -> new Faculty(name, email, passwordHash);
            };

            User saved = userDao.save(newUser);
            System.out.println("Created user successfully: id=" + saved.getId()
                    + ", name='" + saved.getName() + "', role=" + saved.getRole());
            success = true;
        } catch (DataAccessException e) {
            System.err.println("Database error while creating user: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid input: " + e.getMessage());
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirm != null) {
                Arrays.fill(confirm, '\0');
            }
            AbandonedConnectionCleanupThread.checkedShutdown();
        }

        if (!success) {
            System.exit(1);
        }
    }

    private static String promptNonBlank(Console console, String prompt) {
        while (true) {
            String value = console.readLine(prompt);
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
            System.err.println("Input must not be blank.");
        }
    }

    private static String promptEmail(Console console) {
        while (true) {
            String email = promptNonBlank(console, "Email: ");
            if (email.contains("@") && email.indexOf('@') > 0 && email.indexOf('@') < email.length() - 1) {
                return email;
            }
            System.err.println("Please enter a valid email address.");
        }
    }

    private static Role promptRole(Console console) {
        while (true) {
            String input = promptNonBlank(console, "Role (ADMIN, CLUB_LEAD, FACULTY): ");
            try {
                return Role.valueOf(input.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                System.err.println("Invalid role. Choose ADMIN, CLUB_LEAD, or FACULTY.");
            }
        }
    }
}
