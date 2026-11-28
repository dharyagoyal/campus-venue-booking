package com.campusbooking.ui;

import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.User;
import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

/**
 * Shared base panel for dashboard screens with lifecycle hooks and error reporting.
 */
public abstract class BaseScreenPanel extends JPanel {

    protected static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    protected final User currentUser;
    private volatile boolean active = true;

    protected BaseScreenPanel(User currentUser) {
        super(new BorderLayout(10, 10));
        this.currentUser = currentUser;
    }

    /**
     * Reloads this screen's data from the service layer off the EDT.
     */
    public abstract void refreshData();

    /**
     * Marks this screen inactive so late SwingWorker callbacks are ignored after logout/close.
     */
    public void deactivate() {
        active = false;
    }

    protected boolean isPanelActive() {
        return active;
    }

    protected void showError(Throwable cause, String fallbackMessage) {
        if (cause instanceof BookingException) {
            JOptionPane.showMessageDialog(
                    this,
                    cause.getMessage(),
                    "Action Not Allowed",
                    JOptionPane.WARNING_MESSAGE);
        } else if (cause instanceof DataAccessException) {
            System.err.println(fallbackMessage + ": " + cause.getMessage());
            cause.printStackTrace(System.err);
            JOptionPane.showMessageDialog(
                    this,
                    "A database error occurred. Please check your connection and try again.",
                    "Database Error",
                    JOptionPane.ERROR_MESSAGE);
        } else {
            System.err.println(fallbackMessage + ": " + cause.getMessage());
            cause.printStackTrace(System.err);
            JOptionPane.showMessageDialog(
                    this,
                    fallbackMessage,
                    "Unexpected Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
