package com.campusbooking.model;

/**
 * Administrator who can manage venues and approve or reject booking requests.
 */
public class Admin extends User {

    public Admin(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public Admin(Integer id, String name, String email, String passwordHash) {
        super(id, name, email, passwordHash);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    @Override
    public String getDashboardTitle() {
        return "Admin Dashboard";
    }

    @Override
    public boolean canManageVenues() {
        return true;
    }

    @Override
    public boolean canApproveBookings() {
        return true;
    }
}
