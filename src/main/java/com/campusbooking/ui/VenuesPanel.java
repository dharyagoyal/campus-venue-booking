package com.campusbooking.ui;

import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.campusbooking.model.VenueType;
import com.campusbooking.service.VenueService;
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
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Admin screen for viewing, adding, editing, and deleting campus venues.
 */
public class VenuesPanel extends BaseScreenPanel {

    private final VenueService venueService = new VenueService();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[] { "ID", "Name", "Type", "Capacity" }, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return (columnIndex == 0 || columnIndex == 3) ? Integer.class : String.class;
        }
    };

    private final JTable table = TableSupport.createStyledTable(tableModel);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton addButton = new JButton("Add Venue");
    private final JButton editButton = new JButton("Edit Venue");
    private final JButton deleteButton = new JButton("Delete Venue");

    private List<Venue> venues = new ArrayList<>();
    private boolean busy = false;

    public VenuesPanel(User currentUser) {
        super(currentUser);
        initLayout();
    }

    private void initLayout() {
        JPanel topBar = new JPanel(new BorderLayout(8, 0));
        topBar.add(statusLabel, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(refreshButton);
        actions.add(addButton);
        actions.add(editButton);
        actions.add(deleteButton);
        topBar.add(actions, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        table.setAutoCreateRowSorter(true);
        TableSupport.setColumnWidths(table, 60, 240, 140, 100);
        table.getColumnModel().getColumn(0).setCellRenderer(TableSupport.leftAlignedNumberRenderer());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        refreshButton.addActionListener(e -> refreshData());
        addButton.addActionListener(e -> onAdd());
        editButton.addActionListener(e -> onEdit());
        deleteButton.addActionListener(e -> onDelete());
        updateButtonStates();
    }

    @Override
    public void refreshData() {
        if (busy) {
            return;
        }
        setBusy(true, "Loading venues...");

        new SwingWorker<List<Venue>, Void>() {
            @Override
            protected List<Venue> doInBackground() throws Exception {
                return venueService.listVenues(currentUser.getId());
            }

            @Override
            protected void done() {
                if (!isPanelActive()) {
                    return;
                }
                try {
                    venues = get();
                    tableModel.setRowCount(0);
                    for (Venue v : venues) {
                        tableModel.addRow(new Object[] {
                                v.getId(), v.getName(), v.getType().name(), v.getCapacity()
                        });
                    }
                    String msg = venues.isEmpty()
                            ? "No venues found. Click 'Add Venue' to create one."
                            : venues.size() + " venue(s) loaded.";
                    setBusy(false, msg);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setBusy(false, "Loading cancelled.");
                } catch (ExecutionException e) {
                    setBusy(false, "Failed to load venues.");
                    showError(e.getCause(), "Failed to load venues");
                }
            }
        }.execute();
    }

    private void onAdd() {
        VenueFormResult form = showVenueDialog(null);
        if (form == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }
        setBusy(true, "Creating venue...");
        new SwingWorker<Venue, Void>() {
            @Override
            protected Venue doInBackground() throws Exception {
                try {
                    return venueService.createVenue(currentUser.getId(), form.name, form.type, form.capacity);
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
                    showError(e.getCause(), "Failed to create venue");
                }
            }
        }.execute();
    }

    private void onEdit() {
        Venue selected = getSelectedVenue();
        if (selected == null) {
            return;
        }
        VenueFormResult form = showVenueDialog(selected);
        if (form == null || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }
        setBusy(true, "Updating venue...");
        new SwingWorker<Venue, Void>() {
            @Override
            protected Venue doInBackground() throws Exception {
                try {
                    return venueService.updateVenue(
                            currentUser.getId(), selected.getId(), form.name, form.type, form.capacity);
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
                    showError(e.getCause(), "Failed to update venue");
                }
            }
        }.execute();
    }

    private void onDelete() {
        Venue selected = getSelectedVenue();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete venue '" + selected.getName() + "'?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION || !BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        setBusy(true, "Deleting venue...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    venueService.deleteVenue(currentUser.getId(), selected.getId());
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
                    showError(e.getCause(), "Failed to delete venue");
                }
            }
        }.execute();
    }

    private Venue getSelectedVenue() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return venues.get(modelRow);
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        statusLabel.setText(message);
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean hasSelection = table.getSelectedRow() >= 0;
        refreshButton.setEnabled(!busy);
        addButton.setEnabled(!busy);
        editButton.setEnabled(!busy && hasSelection);
        deleteButton.setEnabled(!busy && hasSelection);
    }

    private VenueFormResult showVenueDialog(Venue existing) {
        JTextField nameField = new JTextField(existing != null ? existing.getName() : "", 20);
        JComboBox<VenueType> typeBox = new JComboBox<>(VenueType.values());
        if (existing != null) {
            typeBox.setSelectedItem(existing.getType());
        }
        JSpinner capacitySpinner = new JSpinner(new SpinnerNumberModel(
                existing != null ? existing.getCapacity() : 50, 1, 100_000, 10));

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("Name:"), gbc);
        gbc.gridx = 1;
        panel.add(nameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        panel.add(new JLabel("Type:"), gbc);
        gbc.gridx = 1;
        panel.add(typeBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        panel.add(new JLabel("Capacity:"), gbc);
        gbc.gridx = 1;
        panel.add(capacitySpinner, gbc);

        String title = existing == null ? "Add Venue" : "Edit Venue";
        int result = JOptionPane.showConfirmDialog(
                this, panel, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return null;
        }
        return new VenueFormResult(
                nameField.getText(),
                (VenueType) typeBox.getSelectedItem(),
                (Integer) capacitySpinner.getValue());
    }

    private static final class VenueFormResult {
        final String name;
        final VenueType type;
        final int capacity;

        VenueFormResult(String name, VenueType type, int capacity) {
            this.name = name;
            this.type = type;
            this.capacity = capacity;
        }
    }
}
