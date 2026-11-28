package com.campusbooking.ui;

import com.campusbooking.model.Booking;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.campusbooking.service.BookingService;
import com.campusbooking.service.EventService;
import com.campusbooking.service.VenueService;
import com.campusbooking.util.BackgroundTaskTracker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * Shared screen for CLUB_LEAD and FACULTY users to submit venue booking requests.
 */
public class RequestBookingPanel extends BaseScreenPanel {

    private final EventService eventService = new EventService();
    private final VenueService venueService = new VenueService();
    private final BookingService bookingService = new BookingService();

    private final JComboBox<EventOption> eventCombo = new JComboBox<>();
    private final JComboBox<VenueOption> venueCombo = new JComboBox<>();
    private final JLabel capacityLabel = new JLabel(" ");
    private final JTextField startField = new JTextField(18);
    private final JTextField endField = new JTextField(18);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Refresh Lists");
    private final JButton submitButton = new JButton("Submit Request");

    private boolean busy = false;

    public RequestBookingPanel(User currentUser) {
        super(currentUser);
        initLayout();
    }

    private void initLayout() {
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.add(statusLabel, BorderLayout.WEST);
        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topRight.add(refreshButton);
        topBar.add(topRight, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        JPanel formWrapper = new JPanel(new GridBagLayout());
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        form.add(new JLabel("Event:"), gbc);
        gbc.gridx = 1;
        form.add(eventCombo, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        form.add(new JLabel("Venue:"), gbc);
        gbc.gridx = 1;
        form.add(venueCombo, gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        capacityLabel.setForeground(new Color(70, 70, 70));
        form.add(capacityLabel, gbc);

        LocalDateTime suggestedStart = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0);
        LocalDateTime suggestedEnd = suggestedStart.plusHours(2);
        startField.setText(suggestedStart.format(DATE_TIME_FORMATTER));
        endField.setText(suggestedEnd.format(DATE_TIME_FORMATTER));

        gbc.gridx = 0;
        gbc.gridy = 3;
        form.add(new JLabel("Start Time:"), gbc);
        gbc.gridx = 1;
        form.add(startField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 4;
        form.add(new JLabel("End Time:"), gbc);
        gbc.gridx = 1;
        form.add(endField, gbc);

        gbc.gridx = 1;
        gbc.gridy = 5;
        JLabel formatHint = new JLabel(
                "Local date-time format: yyyy-MM-dd HH:mm (example: "
                        + suggestedStart.format(DATE_TIME_FORMATTER) + ")");
        formatHint.setForeground(new Color(95, 95, 95));
        form.add(formatHint, gbc);

        gbc.gridx = 1;
        gbc.gridy = 6;
        gbc.insets = new Insets(14, 6, 6, 6);
        form.add(submitButton, gbc);

        formWrapper.add(form);
        add(formWrapper, BorderLayout.CENTER);

        venueCombo.addActionListener(e -> updateCapacityLabel());
        refreshButton.addActionListener(e -> refreshData());
        submitButton.addActionListener(e -> onSubmit());
        updateControlStates();
    }

    @Override
    public void refreshData() {
        if (busy) {
            return;
        }
        setBusy(true, "Loading events and venues...");

        new SwingWorker<FormOptions, Void>() {
            @Override
            protected FormOptions doInBackground() throws Exception {
                List<CampusEvent> events = eventService.getEventsForOrganizer(currentUser.getId());
                List<Venue> venues = venueService.listVenues(currentUser.getId());
                return new FormOptions(events, venues);
            }

            @Override
            protected void done() {
                if (!isPanelActive()) {
                    return;
                }
                try {
                    FormOptions data = get();
                    eventCombo.removeAllItems();
                    for (CampusEvent ev : data.events) {
                        eventCombo.addItem(new EventOption(ev));
                    }

                    venueCombo.removeAllItems();
                    for (Venue v : data.venues) {
                        venueCombo.addItem(new VenueOption(v));
                    }
                    updateCapacityLabel();

                    String msg;
                    if (data.events.isEmpty()) {
                        msg = "Create an event in 'My Events' before requesting a booking.";
                    } else if (data.venues.isEmpty()) {
                        msg = "No venues are currently available.";
                    } else {
                        msg = "Select an event, venue, and future time slot.";
                    }
                    setBusy(false, msg);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "Loading cancelled.");
                } catch (ExecutionException e) {
                    setBusy(false, "Failed to load form options.");
                    showError(e.getCause(), "Failed to load events and venues");
                }
            }
        }.execute();
    }

    private void updateCapacityLabel() {
        VenueOption selected = (VenueOption) venueCombo.getSelectedItem();
        if (selected == null) {
            capacityLabel.setText(" ");
        } else {
            capacityLabel.setText("Selected venue capacity: " + selected.venue.getCapacity()
                    + " (" + selected.venue.getType() + ")");
        }
    }

    private void onSubmit() {
        EventOption selectedEvent = (EventOption) eventCombo.getSelectedItem();
        VenueOption selectedVenue = (VenueOption) venueCombo.getSelectedItem();
        if (selectedEvent == null || selectedVenue == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "Please select both an event and a venue.",
                    "Missing Selection",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        LocalDateTime startTime;
        LocalDateTime endTime;
        try {
            startTime = LocalDateTime.parse(startField.getText().trim(), DATE_TIME_FORMATTER);
            endTime = LocalDateTime.parse(endField.getText().trim(), DATE_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Invalid date/time format. Use yyyy-MM-dd HH:mm (for example: 2026-12-01 14:30).",
                    "Invalid Date/Time",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        setBusy(true, "Submitting booking request...");
        new SwingWorker<Booking, Void>() {
            @Override
            protected Booking doInBackground() throws Exception {
                try {
                    return bookingService.requestBooking(
                            currentUser.getId(),
                            selectedEvent.event.getId(),
                            selectedVenue.venue.getId(),
                            startTime,
                            endTime);
                } finally {
                    BackgroundTaskTracker.getInstance().exit();
                }
            }

            @Override
            protected void done() {
                if (!isPanelActive()) {
                    return;
                }
                setBusy(false, " ");
                try {
                    Booking created = get();
                    JOptionPane.showMessageDialog(
                            RequestBookingPanel.this,
                            "Booking request #" + created.getId() + " submitted as PENDING.",
                            "Request Submitted",
                            JOptionPane.INFORMATION_MESSAGE);
                    statusLabel.setText("Booking request #" + created.getId() + " submitted.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(e.getCause(), "Failed to submit booking request");
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        statusLabel.setText(message);
        updateControlStates();
    }

    private void updateControlStates() {
        boolean ready = !busy && eventCombo.getItemCount() > 0 && venueCombo.getItemCount() > 0;
        refreshButton.setEnabled(!busy);
        eventCombo.setEnabled(ready);
        venueCombo.setEnabled(ready);
        startField.setEnabled(ready);
        endField.setEnabled(ready);
        submitButton.setEnabled(ready);
    }

    private static final class FormOptions {
        final List<CampusEvent> events;
        final List<Venue> venues;

        FormOptions(List<CampusEvent> events, List<Venue> venues) {
            this.events = events;
            this.venues = venues;
        }
    }

    private static final class EventOption {
        final CampusEvent event;

        EventOption(CampusEvent event) {
            this.event = event;
        }

        @Override
        public String toString() {
            return event.getTitle() + " (" + event.getExpectedAttendees() + " attendees)";
        }
    }

    private static final class VenueOption {
        final Venue venue;

        VenueOption(Venue venue) {
            this.venue = venue;
        }

        @Override
        public String toString() {
            return venue.getName() + " [" + venue.getType() + ", Cap: " + venue.getCapacity() + "]";
        }
    }
}
