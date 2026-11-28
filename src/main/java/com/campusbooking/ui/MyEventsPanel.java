package com.campusbooking.ui;

import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.User;
import com.campusbooking.service.EventService;
import com.campusbooking.util.BackgroundTaskTracker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Shared screen for CLUB_LEAD and FACULTY users to create, edit, and delete their own events.
 */
public class MyEventsPanel extends BaseScreenPanel {

    private final EventService eventService = new EventService();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Title", "Expected Attendees", "Description" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class;
        }
    };

    private final JTable table = TableSupport.createStyledTable(tableModel);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton createButton = new JButton("Create Event");
    private final JButton editButton = new JButton("Edit Event");
    private final JButton deleteButton = new JButton("Delete Event");

    private List<CampusEvent> events = new ArrayList<>();
    private boolean busy = false;

    public MyEventsPanel(User currentUser) {
        super(currentUser);
        initLayout();
    }

    private void initLayout() {
        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.add(statusLabel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(refreshButton);
        actions.add(createButton);
        actions.add(editButton);
        actions.add(deleteButton);
        topBar.add(actions, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(true);
        TableSupport.setColumnWidths(table, 60, 240, 130, 340);
        table.getColumnModel().getColumn(0).setCellRenderer(TableSupport.leftAlignedNumberRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(TableSupport.dashForBlankRenderer());
        TableSupport.addDoubleClickHandler(table, this::showSelectedDetails);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refreshData());
        createButton.addActionListener(e -> onCreate());
        editButton.addActionListener(e -> onEdit());
        deleteButton.addActionListener(e -> onDelete());
        updateButtonStates();
    }

    @Override
    public void refreshData() {
        if (busy) {
            return;
        }
        setBusy(true, "Loading your events...");

        new SwingWorker<List<CampusEvent>, Void>() {
            @Override
            protected List<CampusEvent> doInBackground() throws Exception {
                return eventService.getEventsForOrganizer(currentUser.getId());
            }

            @Override
            protected void done() {
                if (!isPanelActive()) {
                    return;
                }
                try {
                    events = get();
                    tableModel.setRowCount(0);
                    for (CampusEvent ev : events) {
                        tableModel.addRow(new Object[] {
                                ev.getId(),
                                ev.getTitle(),
                                ev.getExpectedAttendees(),
                                ev.getDescription() != null ? ev.getDescription() : ""
                        });
                    }
                    String msg = events.isEmpty()
                            ? "You have no events yet. Click 'Create Event' to add one."
                            : events.size() + " event(s) loaded.";
                    setBusy(false, msg);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "Loading cancelled.");
                } catch (ExecutionException e) {
                    setBusy(false, "Failed to load events.");
                    showError(e.getCause(), "Failed to load events");
                }
            }
        }.execute();
    }

    private void onCreate() {
        EventFormResult form = showEventDialog(null);
        if (form == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }
        setBusy(true, "Creating event...");
        new SwingWorker<CampusEvent, Void>() {
            @Override
            protected CampusEvent doInBackground() throws Exception {
                try {
                    return eventService.createEvent(
                            currentUser.getId(), form.title, form.description, form.attendees);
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
                    get();
                    refreshData();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(e.getCause(), "Failed to create event");
                }
            }
        }.execute();
    }

    private void onEdit() {
        CampusEvent selected = getSelectedEvent();
        if (selected == null) {
            return;
        }
        EventFormResult form = showEventDialog(selected);
        if (form == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }
        setBusy(true, "Updating event...");
        new SwingWorker<CampusEvent, Void>() {
            @Override
            protected CampusEvent doInBackground() throws Exception {
                try {
                    return eventService.updateEvent(
                            currentUser.getId(), selected.getId(), form.title, form.description, form.attendees);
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
                    get();
                    refreshData();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(e.getCause(), "Failed to update event");
                }
            }
        }.execute();
    }

    private void onDelete() {
        CampusEvent selected = getSelectedEvent();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete event '" + selected.getTitle() + "'?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        setBusy(true, "Deleting event...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    eventService.deleteEvent(currentUser.getId(), selected.getId());
                    return null;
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
                    get();
                    refreshData();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(e.getCause(), "Failed to delete event");
                }
            }
        }.execute();
    }

    private void showSelectedDetails() {
        CampusEvent selected = getSelectedEvent();
        if (selected == null) {
            return;
        }
        TableSupport.showDetailsDialog(
                this,
                "Event #" + selected.getId() + " Details",
                new String[][] {
                        { "Title", selected.getTitle() },
                        { "Expected Attendees", String.valueOf(selected.getExpectedAttendees()) }
                },
                "Description",
                selected.getDescription());
    }

    private CampusEvent getSelectedEvent() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return events.get(modelRow);
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        statusLabel.setText(message);
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean hasSelection = table.getSelectedRow() >= 0;
        refreshButton.setEnabled(!busy);
        createButton.setEnabled(!busy);
        editButton.setEnabled(!busy && hasSelection);
        deleteButton.setEnabled(!busy && hasSelection);
    }

    private EventFormResult showEventDialog(CampusEvent existing) {
        JTextField titleField = new JTextField(existing != null ? existing.getTitle() : "", 22);
        JSpinner attendeesSpinner = new JSpinner(new SpinnerNumberModel(
                existing != null ? existing.getExpectedAttendees() : 40, 1, 100_000, 5));
        JTextArea descriptionArea = new JTextArea(
                existing != null && existing.getDescription() != null ? existing.getDescription() : "", 4, 22);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("Title:"), gbc);
        gbc.gridx = 1;
        panel.add(titleField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        panel.add(new JLabel("Expected Attendees:"), gbc);
        gbc.gridx = 1;
        panel.add(attendeesSpinner, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        panel.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1;
        panel.add(new JScrollPane(descriptionArea), gbc);

        String title = existing == null ? "Create Event" : "Edit Event";
        int result = JOptionPane.showConfirmDialog(
                this, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }
        return new EventFormResult(
                titleField.getText(),
                descriptionArea.getText(),
                (Integer) attendeesSpinner.getValue());
    }

    private static final class EventFormResult {
        final String title;
        final String description;
        final int attendees;

        EventFormResult(String title, String description, int attendees) {
            this.title = title;
            this.description = description;
            this.attendees = attendees;
        }
    }
}
