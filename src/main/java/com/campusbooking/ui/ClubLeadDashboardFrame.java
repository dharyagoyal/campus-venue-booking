package com.campusbooking.ui;

import com.campusbooking.model.User;

/**
 * Dashboard for CLUB_LEAD users.
 */
public class ClubLeadDashboardFrame extends BaseDashboardFrame {

    public ClubLeadDashboardFrame(User clubLead, Runnable onFinalExit) {
        super(clubLead, onFinalExit);

        addNavItem("events", "My Events",
                createPlaceholderPanel("My Events",
                        "Create and manage your club's campus events."));
        addNavItem("request", "Request Booking",
                createPlaceholderPanel("Request Booking",
                        "Check venue capacity and submit new booking requests."));
        addNavItem("bookings", "My Bookings",
                createPlaceholderPanel("My Bookings",
                        "Track approval status, reviewer remarks, and cancellations."));
        showCard("events");
    }
}
