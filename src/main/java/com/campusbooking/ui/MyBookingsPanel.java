package com.campusbooking.ui;

import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingDetails;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.User;
import com.campusbooking.service.BookingService;
import com.campusbooking.util.BackgroundTaskTracker;
import com.campusbooking.util.CsvExporter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Shared screen for CLUB_LEAD and FACULTY users to track, cancel, and export their bookings.
 */
public class MyBookingsPanel extends BaseScreenPanel {

    private final BookingService bookingService = new BookingService();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Event", "Venue", "Attendees", "Start", "End", "Status", "Admin Remarks" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 0 || columnIndex == 3) {
                return Integer.class;
            }
            if (columnIndex == 4 || columnIndex == 5) {
                return LocalDateTime.class;
            }
            return String.class;
        }
    };

    private final JTable table = TableSupport.createStyledTable(tableModel);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton cancelButton = new JButton("Cancel Booking");
    private final JButton exportButton = new JButton("Export CSV");

    private List<BookingDetails> bookings = new ArrayList<>();
    private boolean busy = false;

    public MyBookingsPanel(User currentUser) {
        super(currentUser);
        initLayout();
    }

    private void initLayout() {
        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.add(statusLabel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(refreshButton);
        actions.add(cancelButton);
        actions.add(exportButton);
        topBar.add(actions, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(true);
        TableSupport.setColumnWidths(table, 60, 210, 160, 90, 155, 155, 105, 240);
        table.getColumnModel().getColumn(0).setCellRenderer(TableSupport.leftAlignedNumberRenderer());
        table.getColumnModel().getColumn(4).setCellRenderer(TableSupport.dateTimeRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(TableSupport.dateTimeRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(TableSupport.statusRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(TableSupport.dashForBlankRenderer());
        TableSupport.addDoubleClickHandler(table, this::showSelectedDetails);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refreshData());
        cancelButton.addActionListener(e -> onCancel());
        exportButton.addActionListener(e -> CsvExporter.exportTable(this, table, "my-bookings.csv"));
        updateButtonStates();
    }

    @Override
    public void refreshData() {
        if (busy) {
            return;
        }
        setBusy(true, "Loading your bookings...");

        new SwingWorker<List<BookingDetails>, Void>() {
            @Override
            protected List<BookingDetails> doInBackground() throws Exception {
                return bookingService.getBookingsForOrganizer(currentUser.getId());
            }

            @Override
            protected void done() {
                if (!isPanelActive()) {
                    return;
                }
                try {
                    bookings = get();
                    tableModel.setRowCount(0);
                    for (BookingDetails d : bookings) {
                        Booking b = d.getBooking();
                        tableModel.addRow(new Object[] {
                                b.getId(),
                                d.getEventTitle(),
                                d.getVenueName(),
                                d.getExpectedAttendees(),
                                b.getStartTime(),
                                b.getEndTime(),
                                b.getStatus().name(),
                                b.getRemarks() != null ? b.getRemarks() : ""
                        });
                    }
                    String msg = bookings.isEmpty()
                            ? "You have no booking requests yet."
                            : bookings.size() + " booking(s) loaded.";
                    setBusy(false, msg);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "Loading cancelled.");
                } catch (ExecutionException e) {
                    setBusy(false, "Failed to load bookings.");
                    showError(e.getCause(), "Failed to load bookings");
                }
            }
        }.execute();
    }

    private void onCancel() {
        BookingDetails selected = getSelectedBooking();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Cancel booking #" + selected.getBooking().getId()
                        + " for '" + selected.getEventTitle() + "'?",
                "Confirm Cancel",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        setBusy(true, "Cancelling booking...");
        new SwingWorker<Booking, Void>() {
            @Override
            protected Booking doInBackground() throws Exception {
                try {
                    return bookingService.cancel(currentUser.getId(), selected.getBooking().getId());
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
                    showError(e.getCause(), "Failed to cancel booking");
                }
            }
        }.execute();
    }

    private void showSelectedDetails() {
        BookingDetails selected = getSelectedBooking();
        if (selected == null) {
            return;
        }
        Booking b = selected.getBooking();
        TableSupport.showDetailsDialog(
                this,
                "Booking #" + b.getId() + " Details",
                new String[][] {
                        { "Event", selected.getEventTitle() },
                        { "Venue", selected.getVenueName() },
                        { "Expected Attendees", String.valueOf(selected.getExpectedAttendees()) },
                        { "Start Time", b.getStartTime().format(TableSupport.DISPLAY_DATE_TIME) },
                        { "End Time", b.getEndTime().format(TableSupport.DISPLAY_DATE_TIME) },
                        { "Status", b.getStatus().name() }
                },
                "Admin Remarks",
                b.getRemarks());
    }

    private BookingDetails getSelectedBooking() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return bookings.get(modelRow);
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        statusLabel.setText(message);
        updateButtonStates();
    }

    private void updateButtonStates() {
        BookingDetails selected = getSelectedBooking();
        boolean cancellable = selected != null
                && (selected.getBooking().getStatus() == BookingStatus.PENDING
                        || selected.getBooking().getStatus() == BookingStatus.APPROVED);

        refreshButton.setEnabled(!busy);
        exportButton.setEnabled(!busy && table.getRowCount() > 0);
        cancelButton.setEnabled(!busy && cancellable);
    }
}
