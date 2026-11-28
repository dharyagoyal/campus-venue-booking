package com.campusbooking.ui;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.User;
import com.campusbooking.service.PendingRequestMonitor;
import java.awt.Color;
import java.awt.Font;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/**
 * Dashboard for ADMIN users, including a live pending-request counter.
 */
public class AdminDashboardFrame extends BaseDashboardFrame {

    private static final long MONITOR_INTERVAL_MS = 5000;

    private final JLabel pendingCountLabel = new JLabel("Pending requests: ...");
    private final PendingRequestMonitor monitor;
    private volatile boolean active = true;

    public AdminDashboardFrame(User admin, Runnable onFinalExit) {
        super(admin, onFinalExit);

        pendingCountLabel.setFont(pendingCountLabel.getFont().deriveFont(Font.BOLD, 13f));
        pendingCountLabel.setForeground(new Color(45, 105, 190));
        addHeaderWidget(pendingCountLabel);

        addNavItem("venues", "Manage Venues",
                createPlaceholderPanel("Manage Venues",
                        "Add and edit auditoriums, seminar halls, and labs."));
        addNavItem("review", "Review Bookings",
                createPlaceholderPanel("Review Bookings",
                        "Approve or reject pending venue booking requests."));
        showCard("review");

        this.monitor = new PendingRequestMonitor(
                new BookingDao(),
                MONITOR_INTERVAL_MS,
                new PendingRequestMonitor.Listener() {
                    @Override
                    public void onPendingCount(int pendingCount) {
                        SwingUtilities.invokeLater(() -> {
                            if (active) {
                                pendingCountLabel.setForeground(new Color(45, 105, 190));
                                pendingCountLabel.setText("Pending requests: " + pendingCount);
                            }
                        });
                    }

                    @Override
                    public void onError(DataAccessException error) {
                        SwingUtilities.invokeLater(() -> {
                            if (active) {
                                pendingCountLabel.setForeground(new Color(180, 40, 40));
                                pendingCountLabel.setText("Pending requests: unavailable");
                            }
                        });
                    }
                });
        this.monitor.start();
    }

    @Override
    protected void stopWorkersAsync() {
        active = false;
        // Stop on a short helper thread so join() inside monitor.stop() never blocks the Swing EDT.
        new Thread(monitor::stop, "StopPendingMonitor").start();
    }

    @Override
    protected void stopWorkersBlocking() {
        active = false;
        monitor.stop();
    }
}
