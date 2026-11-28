package com.campusbooking.model;

/**
 * Student club leader who creates events and requests venue bookings.
 */
public class ClubLead extends User {

    public ClubLead(String name, String email, String passwordHash) {
        super(name, email, passwordHash);
    }

    public ClubLead(Integer id, String name, String email, String passwordHash) {
        super(id, name, email, passwordHash);
    }

    @Override
    public Role getRole() {
        return Role.CLUB_LEAD;
    }

    @Override
    public String getDashboardTitle() {
        return "Club Lead Dashboard";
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
