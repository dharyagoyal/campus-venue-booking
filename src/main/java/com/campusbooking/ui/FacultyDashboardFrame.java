package com.campusbooking.ui;

import com.campusbooking.model.User;

/**
 * Dashboard for FACULTY users, sharing the standard organizer screens.
 */
public class FacultyDashboardFrame extends BaseDashboardFrame {

    public FacultyDashboardFrame(User faculty, Runnable onFinalExit) {
        super(faculty, onFinalExit);

        addNavItem("events", "My Events", new MyEventsPanel(faculty));
        addNavItem("request", "Request Booking", new RequestBookingPanel(faculty));
        addNavItem("bookings", "My Bookings", new MyBookingsPanel(faculty));
        showCard("events");
    }
}
