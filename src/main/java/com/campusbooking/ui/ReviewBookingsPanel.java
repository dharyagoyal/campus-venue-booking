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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * Admin screen for reviewing, filtering, approving, rejecting, and exporting bookings.
 */
public class ReviewBookingsPanel extends BaseScreenPanel {

    private final BookingService bookingService = new BookingService();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Event", "Organizer", "Venue", "Attendees", "Start", "End", "Status", "Remarks" },
            0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 0 || columnIndex == 4) {
                return Integer.class;
            }
            if (columnIndex == 5 || columnIndex == 6) {
                return LocalDateTime.class;
            }
            return String.class;
        }
    };

    private final JTable table = TableSupport.createStyledTable(tableModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(tableModel);
    private final JComboBox<String> statusFilter = new JComboBox<>(
            new String[] { "ALL", "PENDING", "APPROVED", "REJECTED", "CANCELLED" });
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton approveButton = new JButton("Approve");
    private final JButton rejectButton = new JButton("Reject");
    private final JButton exportButton = new JButton("Export CSV");

    private List<BookingDetails> bookings = new ArrayList<>();
    private boolean busy = false;

    public ReviewBookingsPanel(User currentUser) {
        super(currentUser);
        initLayout();
    }

    private void initLayout() {
        JPanel topBar = new JPanel(new BorderLayout(8, 0));

        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftPanel.add(new JLabel("Filter:"));
        leftPanel.add(statusFilter);
        leftPanel.add(statusLabel);
        topBar.add(leftPanel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(refreshButton);
        actions.add(approveButton);
        actions.add(rejectButton);
        actions.add(exportButton);
        topBar.add(actions, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        table.setRowSorter(sorter);
        TableSupport.setColumnWidths(table, 60, 210, 150, 160, 90, 155, 155, 105, 240);
        table.getColumnModel().getColumn(0).setCellRenderer(TableSupport.leftAlignedNumberRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(TableSupport.dateTimeRenderer());
        table.getColumnModel().getColumn(6).setCellRenderer(TableSupport.dateTimeRenderer());
        table.getColumnModel().getColumn(7).setCellRenderer(TableSupport.statusRenderer());
        table.getColumnModel().getColumn(8).setCellRenderer(TableSupport.dashForBlankRenderer());
        TableSupport.addDoubleClickHandler(table, this::showSelectedDetails);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        statusFilter.addActionListener(e -> applyFilter());
        refreshButton.addActionListener(e -> refreshData());
        approveButton.addActionListener(e -> onApprove());
        rejectButton.addActionListener(e -> onReject());
        exportButton.addActionListener(e -> CsvExporter.exportTable(this, table, "bookings-review.csv"));
        updateButtonStates();
    }

    private void applyFilter() {
        String selected = (String) statusFilter.getSelectedItem();
        if (selected == null || "ALL".equals(selected)) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("^" + selected + "$", 7));
        }
        updateButtonStates();
    }

    @Override
    public void refreshData() {
        if (busy) {
            return;
        }
        setBusy(true, "Loading bookings...");

        new SwingWorker<List<BookingDetails>, Void>() {
            @Override
            protected List<BookingDetails> doInBackground() throws Exception {
                return bookingService.getAllBookingsForAdmin(currentUser.getId());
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
                                d.getOrganizerName(),
                                d.getVenueName(),
                                d.getExpectedAttendees(),
                                b.getStartTime(),
                                b.getEndTime(),
                                b.getStatus().name(),
                                b.getRemarks() != null ? b.getRemarks() : ""
                        });
                    }
                    String msg = bookings.isEmpty()
                            ? "No booking requests found yet."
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

    private void onApprove() {
        BookingDetails selected = getSelectedBooking();
        if (selected == null) {
            return;
        }
        String remarks = JOptionPane.showInputDialog(
                this,
                "Optional approval remarks for '" + selected.getEventTitle() + "':",
                "Approve Booking",
                JOptionPane.PLAIN_MESSAGE);
        if (remarks == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return; // User cancelled dialog or app is shutting down
        }

        setBusy(true, "Approving booking...");
        new SwingWorker<Booking, Void>() {
            @Override
            protected Booking doInBackground() throws Exception {
                try {
                    return bookingService.approve(currentUser.getId(), selected.getBooking().getId(), remarks);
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
                    showError(e.getCause(), "Failed to approve booking");
                }
            }
        }.execute();
    }

    private void onReject() {
        BookingDetails selected = getSelectedBooking();
        if (selected == null) {
            return;
        }
        String remarks = JOptionPane.showInputDialog(
                this,
                "Reason for rejecting '" + selected.getEventTitle() + "' (required):",
                "Reject Booking",
                JOptionPane.PLAIN_MESSAGE);
        if (remarks == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        setBusy(true, "Rejecting booking...");
        new SwingWorker<Booking, Void>() {
            @Override
            protected Booking doInBackground() throws Exception {
                try {
                    return bookingService.reject(currentUser.getId(), selected.getBooking().getId(), remarks);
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
                    showError(e.getCause(), "Failed to reject booking");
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
                        { "Organizer", selected.getOrganizerName() },
                        { "Venue", selected.getVenueName() },
                        { "Expected Attendees", String.valueOf(selected.getExpectedAttendees()) },
                        { "Start Time", b.getStartTime().format(TableSupport.DISPLAY_DATE_TIME) },
                        { "End Time", b.getEndTime().format(TableSupport.DISPLAY_DATE_TIME) },
                        { "Status", b.getStatus().name() }
                },
                "Remarks",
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
        boolean isPending = selected != null && selected.getBooking().getStatus() == BookingStatus.PENDING;

        refreshButton.setEnabled(!busy);
        statusFilter.setEnabled(!busy);
        exportButton.setEnabled(!busy && table.getRowCount() > 0);
        approveButton.setEnabled(!busy && isPending);
        rejectButton.setEnabled(!busy && isPending);
    }
}
