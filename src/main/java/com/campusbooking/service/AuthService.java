package com.campusbooking.service;

import com.campusbooking.dao.UserDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.User;
import com.campusbooking.util.PasswordUtil;
import java.util.Arrays;
import java.util.Optional;

/**
 * Handles user authentication against the {@code users} table.
 */
public class AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password.";

    private final UserDao userDao;

    public AuthService() {
        this(new UserDao());
    }

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    /**
     * Authenticates a user by email and password.
     * Uses the same error message for both unknown email and wrong password,
     * while database errors are reported separately via {@link DataAccessException}.
     */
    public User login(String email, char[] password)
            throws UnauthorizedActionException, DataAccessException {
        try {
            if (email == null || email.trim().isEmpty() || password == null || password.length == 0) {
                throw new UnauthorizedActionException(INVALID_CREDENTIALS_MESSAGE);
            }

            Optional<User> userOpt = userDao.findByEmail(email.trim());
            if (userOpt.isEmpty()) {
                throw new UnauthorizedActionException(INVALID_CREDENTIALS_MESSAGE);
            }

            User user = userOpt.get();
            if (!PasswordUtil.verify(password, user.getPasswordHash())) {
                throw new UnauthorizedActionException(INVALID_CREDENTIALS_MESSAGE);
            }
            return user;
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }
}
