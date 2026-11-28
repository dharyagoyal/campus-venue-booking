package com.campusbooking.ui;

import com.campusbooking.model.User;

/**
 * Dashboard for CLUB_LEAD users, sharing the standard organizer screens.
 */
public class ClubLeadDashboardFrame extends BaseDashboardFrame {

    public ClubLeadDashboardFrame(User clubLead, Runnable onFinalExit) {
        super(clubLead, onFinalExit);

        addNavItem("events", "My Events", new MyEventsPanel(clubLead));
        addNavItem("request", "Request Booking", new RequestBookingPanel(clubLead));
        addNavItem("bookings", "My Bookings", new MyBookingsPanel(clubLead));
        showCard("events");
    }
}
