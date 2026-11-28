package com.campusbooking.model;

/**
 * Base class for all system users ({@link Admin}, {@link ClubLead}, {@link Faculty}).
 * A {@code null} {@code id} represents a new user not yet saved in the database;
 * a positive {@code id} represents a persisted row from {@code users}.
 */
public abstract class User {

    private final Integer id;
    private String name;
    private String email;
    private String passwordHash;

    /**
     * Creates a new unsaved user (with {@code id = null}).
     */
    protected User(String name, String email, String passwordHash) {
        this(null, name, email, passwordHash);
    }

    /**
     * Creates a user loaded from the database (with a positive {@code id}).
     */
    protected User(Integer id, String name, String email, String passwordHash) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("User id must be positive when provided.");
        }
        this.id = id;
        this.name = requireNonBlank(name, "User name");
        this.email = requireNonBlank(email, "User email");
        this.passwordHash = requireNonBlank(passwordHash, "Password hash");
    }

    public abstract Role getRole();

    public abstract String getDashboardTitle();

    public abstract boolean canManageVenues();

    public abstract boolean canApproveBookings();

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = requireNonBlank(name, "User name");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = requireNonBlank(email, "User email");
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = requireNonBlank(passwordHash, "Password hash");
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id
                + ", name='" + name + '\''
                + ", email='" + email + '\''
                + ", role=" + getRole() + '}';
    }
}
