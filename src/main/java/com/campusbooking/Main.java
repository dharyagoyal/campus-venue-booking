package com.campusbooking;

import com.campusbooking.ui.LoginFrame;
import com.formdev.flatlaf.FlatLightLaf;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;

/**
 * Application entry point that initializes FlatLaf and launches the Swing login window on the EDT.
 */
public class Main {

    public static void main(String[] args) {
        AtomicBoolean shutdownDone = new AtomicBoolean(false);
        Runnable onFinalExit = () -> {
            if (shutdownDone.compareAndSet(false, true)) {
                AbandonedConnectionCleanupThread.checkedShutdown();
            }
        };

        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            new LoginFrame(onFinalExit).setVisible(true);
        });
    }
}
