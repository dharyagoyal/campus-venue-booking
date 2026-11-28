package com.campusbooking.ui;

import com.campusbooking.model.User;

/**
 * Dashboard for FACULTY users.
 */
public class FacultyDashboardFrame extends BaseDashboardFrame {

    public FacultyDashboardFrame(User faculty, Runnable onFinalExit) {
        super(faculty, onFinalExit);

        addNavItem("events", "My Events",
                createPlaceholderPanel("My Events",
                        "Create and manage academic or departmental events."));
        addNavItem("request", "Request Booking",
                createPlaceholderPanel("Request Booking",
                        "Check venue availability and request campus venues."));
        addNavItem("bookings", "My Bookings",
                createPlaceholderPanel("My Bookings",
                        "View status updates, remarks, and cancel upcoming bookings."));
        showCard("events");
    }
}
