package com.campusbooking.model;

/**
 * Faculty member who creates academic or departmental events and requests venue bookings.
 */
public class Faculty extends User {

    public Faculty(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public Faculty(Integer id, String name, String email, String passwordHash) {
        super(id, name, email, passwordHash);
    }

    @Override
    public Role getRole() {
        return Role.FACULTY;
    }

    @Override
    public String getDashboardTitle() {
        return "Faculty Dashboard";
    }

    @Override
    public boolean canManageVenues() {
        return false;
    }

    @Override
    public boolean canApproveBookings() {
        return false;
    }
}
