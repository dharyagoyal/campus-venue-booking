package com.campusbooking.ui;

import com.campusbooking.model.BookingStatus;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToolTip;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;

/**
 * Reusable table styling, renderers, plain-text truncation tooltips, and detail dialog helpers.
 */
public final class TableSupport {

    public static final DateTimeFormatter DISPLAY_DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private TableSupport() {
        // Utility class
    }

    /**
     * Creates a styled JTable with horizontal scrolling, increased row height,
     * and plain-text tooltips for truncated cells.
     */
    public static JTable createStyledTable(TableModel model) {
        JTable table = new JTable(model) {
            @Override
            public JToolTip createToolTip() {
                JToolTip tip = super.createToolTip();
                tip.putClientProperty("html.disable", Boolean.TRUE);
                return tip;
            }

            @Override
            public String getToolTipText(MouseEvent e) {
                int viewRow = rowAtPoint(e.getPoint());
                int viewCol = columnAtPoint(e.getPoint());
                if (viewRow < 0 || viewCol < 0) {
                    return null;
                }
                TableCellRenderer renderer = getCellRenderer(viewRow, viewCol);
                Component comp = prepareRenderer(renderer, viewRow, viewCol);
                int colWidth = getColumnModel().getColumn(viewCol).getWidth();
                if (comp.getPreferredSize().width <= colWidth) {
                    return null;
                }
                Object value = getValueAt(viewRow, viewCol);
                if (value == null) {
                    return null;
                }
                String text = formatForTooltip(value);
                return text.isEmpty() ? null : text;
            }
        };

        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        return table;
    }

    public static void setColumnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnModel().getColumnCount(); i++) {
            TableColumn col = table.getColumnModel().getColumn(i);
            col.setPreferredWidth(widths[i]);
            col.setMinWidth(Math.min(50, widths[i]));
        }
    }

    public static TableCellRenderer leftAlignedNumberRenderer() {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
        renderer.setHorizontalAlignment(SwingConstants.LEFT);
        return renderer;
    }

    public static TableCellRenderer dateTimeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value instanceof LocalDateTime dt) {
                    setText(dt.format(DISPLAY_DATE_TIME));
                } else {
                    setText(value == null ? "" : value.toString());
                }
            }
        };
    }

    public static TableCellRenderer dashForBlankRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value == null || value.toString().trim().isEmpty()) {
                    setText("—");
                } else {
                    setText(value.toString());
                }
            }
        };
    }

    public static TableCellRenderer statusRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (isSelected) {
                    setForeground(table.getSelectionForeground());
                } else if (value != null) {
                    String statusText = value.toString();
                    if (BookingStatus.PENDING.name().equals(statusText)) {
                        setForeground(new Color(180, 110, 0));
                    } else if (BookingStatus.APPROVED.name().equals(statusText)) {
                        setForeground(new Color(25, 130, 60));
                    } else if (BookingStatus.REJECTED.name().equals(statusText)) {
                        setForeground(new Color(185, 40, 40));
                    } else if (BookingStatus.CANCELLED.name().equals(statusText)) {
                        setForeground(new Color(110, 110, 110));
                    } else {
                        setForeground(table.getForeground());
                    }
                }
                return this;
            }
        };
    }

    public static void addDoubleClickHandler(JTable table, Runnable action) {
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
                        && table.rowAtPoint(e.getPoint()) >= 0) {
                    action.run();
                }
            }
        });
    }

    /**
     * Shows a read-only detail dialog with key-value fields and a wrapped text area for long notes.
     */
    public static void showDetailsDialog(
            Component parent,
            String title,
            String[][] fields,
            String longFieldLabel,
            String longFieldValue) {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel grid = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.anchor = GridBagConstraints.WEST;

        for (int i = 0; i < fields.length; i++) {
            gbc.gridx = 0;
            gbc.gridy = i;
            gbc.weightx = 0;
            JLabel label = new JLabel(fields[i][0] + ":");
            label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
            grid.add(label, gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            grid.add(new JLabel(fields[i][1]), gbc);
        }
        root.add(grid, BorderLayout.NORTH);

        if (longFieldLabel != null) {
            JPanel textSection = new JPanel(new BorderLayout(4, 4));
            JLabel areaLabel = new JLabel(longFieldLabel + ":");
            areaLabel.setFont(areaLabel.getFont().deriveFont(java.awt.Font.BOLD));
            textSection.add(areaLabel, BorderLayout.NORTH);

            JTextArea area = new JTextArea(
                    longFieldValue == null || longFieldValue.trim().isEmpty() ? "—" : longFieldValue, 5, 36);
            area.setEditable(false);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            JScrollPane scroll = new JScrollPane(area);
            scroll.setPreferredSize(new Dimension(420, 110));
            textSection.add(scroll, BorderLayout.CENTER);
            root.add(textSection, BorderLayout.CENTER);
        }

        JOptionPane.showMessageDialog(parent, root, title, JOptionPane.PLAIN_MESSAGE);
    }

    private static String formatForTooltip(Object value) {
        if (value instanceof LocalDateTime dt) {
            return dt.format(DISPLAY_DATE_TIME);
        }
        return value.toString().trim();
    }
}
