package com.campusbooking;

import com.campusbooking.dao.UserDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.User;
import com.campusbooking.service.AuthService;
import com.campusbooking.util.PasswordUtil;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

/**
 * Verification program for Phase 5 password hashing and authentication.
 */
public class AuthCheck {

    private static boolean allPassed = true;

    public static void main(String[] args) {
        UserDao userDao = new UserDao();
        AuthService authService = new AuthService(userDao);

        String suffix = String.valueOf(System.currentTimeMillis());
        String email = "authcheck_" + suffix + "@test.campus.edu";
        Integer tempUserId = null;

        try {
            String rawPassword = "StrongPassword123";
            String hash1 = PasswordUtil.hash(rawPassword.toCharArray());
            String hash2 = PasswordUtil.hash(rawPassword.toCharArray());

            check("Different hashes generated for the same password", !hash1.equals(hash2));
            check("Malformed hash fails safely",
                    !PasswordUtil.verify(rawPassword.toCharArray(), "not-a-valid-hash")
                            && !PasswordUtil.verify(rawPassword.toCharArray(), "pbkdf2_sha256$bad$salt$hash")
                            && !PasswordUtil.verify(rawPassword.toCharArray(), null));

            User savedUser = userDao.save(new ClubLead("AuthCheck User " + suffix, email, hash1));
            tempUserId = savedUser.getId();

            User loggedIn = authService.login(email, rawPassword.toCharArray());
            check("Correct password logs in", loggedIn.getId().equals(tempUserId));

            String wrongPasswordMessage = null;
            try {
                authService.login(email, "WrongPassword999".toCharArray());
            } catch (UnauthorizedActionException e) {
                wrongPasswordMessage = e.getMessage();
            }
            check("Wrong password rejected", wrongPasswordMessage != null);

            String unknownEmailMessage = null;
            try {
                authService.login("missing_" + suffix + "@test.campus.edu", rawPassword.toCharArray());
            } catch (UnauthorizedActionException e) {
                unknownEmailMessage = e.getMessage();
            }
            check("Unknown email rejected with same message",
                    unknownEmailMessage != null && unknownEmailMessage.equals(wrongPasswordMessage));

        } catch (Exception e) {
            allPassed = false;
            System.out.println("FAIL: Unexpected exception in AuthCheck: " + e.getMessage());
            e.printStackTrace(System.out);
        } finally {
            if (tempUserId != null) {
                try {
                    if (!userDao.delete(tempUserId)) {
                        allPassed = false;
                        System.err.println("Cleanup failed: user id=" + tempUserId + " was not deleted.");
                    }
                } catch (DataAccessException e) {
                    allPassed = false;
                    System.err.println("Cleanup failed for user id=" + tempUserId + ": " + e.getMessage());
                }
            }
            AbandonedConnectionCleanupThread.checkedShutdown();
        }

        if (!allPassed) {
            System.exit(1);
        }
    }

    private static void check(String label, boolean passed) {
        if (!passed) {
            allPassed = false;
        }
        System.out.println((passed ? "PASS" : "FAIL") + ": " + label);
    }
}
