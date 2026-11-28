package com.campusbooking.util;

import java.awt.Component;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Reusable CSV export helper for Swing tables.
 * Exports the currently filtered and sorted view rows using UTF-8,
 * RFC-4180 quoting, and spreadsheet formula-injection protection.
 */
public final class CsvExporter {

    private static final DateTimeFormatter CSV_DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private CsvExporter() {
        // Utility class
    }

    /**
     * Prompts the user for a destination CSV file, confirms overwrite if needed,
     * and writes the table's current view rows off the EDT.
     */
    public static void exportTable(Component parent, JTable table, String defaultFileName) {
        if (table.getRowCount() == 0) {
            JOptionPane.showMessageDialog(
                    parent,
                    "There are no rows to export.",
                    "Export CSV",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export to CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        chooser.setSelectedFile(new File(defaultFileName));

        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        if (file.exists()) {
            int choice = JOptionPane.showConfirmDialog(
                    parent,
                    "File '" + file.getName() + "' already exists. Overwrite it?",
                    "Confirm Overwrite",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }

        // Snapshot headers and visible (filtered/sorted) rows on the EDT before background I/O.
        List<String> headers = new ArrayList<>();
        for (int col = 0; col < table.getColumnCount(); col++) {
            headers.add(table.getColumnName(col));
        }

        List<List<String>> rows = new ArrayList<>();
        for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
            List<String> row = new ArrayList<>();
            for (int col = 0; col < table.getColumnCount(); col++) {
                Object value = table.getValueAt(viewRow, col);
                if (value instanceof LocalDateTime dt) {
                    row.add(dt.format(CSV_DATE_TIME));
                } else {
                    row.add(value == null ? "" : value.toString());
                }
            }
            rows.add(row);
        }

        if (!BackgroundTaskTracker.getInstance().tryEnter()) {
            return;
        }

        final File targetFile = file;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    writeCsv(targetFile, headers, rows);
                    return null;
                } finally {
                    BackgroundTaskTracker.getInstance().exit();
                }
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(
                            parent,
                            "Exported " + rows.size() + " row(s) to " + targetFile.getName(),
                            "Export Complete",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    System.err.println("CSV export failed: " + cause.getMessage());
                    JOptionPane.showMessageDialog(
                            parent,
                            "Could not export CSV file: " + cause.getMessage(),
                            "Export Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    static void writeCsv(File file, List<String> headers, List<List<String>> rows) throws IOException {
        try (Writer writer = new OutputStreamWriter(
                new BufferedOutputStream(new FileOutputStream(file)), StandardCharsets.UTF_8)) {
            writeRow(writer, headers);
            for (List<String> row : rows) {
                writeRow(writer, row);
            }
        }
    }

    private static void writeRow(Writer writer, List<String> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escapeCell(cells.get(i)));
        }
        writer.write('\n');
    }

    static String escapeCell(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String safe = sanitizeFormula(raw);
        boolean needsQuotes = safe.indexOf(',') >= 0
                || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0
                || safe.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static String sanitizeFormula(String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
