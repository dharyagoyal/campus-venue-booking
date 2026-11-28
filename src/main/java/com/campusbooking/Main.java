package com.campusbooking;

import com.campusbooking.ui.BaseDashboardFrame;
import com.campusbooking.ui.LoginFrame;
import com.campusbooking.util.BackgroundTaskTracker;
import com.formdev.flatlaf.FlatLightLaf;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.awt.Desktop;
import java.awt.Frame;
import java.awt.event.WindowEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;

/**
 * Application entry point that initializes FlatLaf, macOS Cmd+Q handling,
 * and launches the Swing login window on the EDT.
 */
public class Main {

    public static void main(String[] args) {
        AtomicBoolean shutdownDone = new AtomicBoolean(false);
        AtomicBoolean quitRequested = new AtomicBoolean(false);

        Runnable onFinalExit = () -> {
            BackgroundTaskTracker.getInstance().beginShutdown();
            if (shutdownDone.compareAndSet(false, true)) {
                BackgroundTaskTracker.getInstance().beginShutdownAndAwait();
                AbandonedConnectionCleanupThread.checkedShutdown();
            }
        };

        registerQuitHandler(quitRequested, onFinalExit);

        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            new LoginFrame(onFinalExit).setVisible(true);
        });
    }

    private static void registerQuitHandler(AtomicBoolean quitRequested, Runnable onFinalExit) {
        if (!Desktop.isDesktopSupported()) {
            return;
        }
        Desktop desktop = Desktop.getDesktop();
        if (!desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            return;
        }
        desktop.setQuitHandler((event, response) -> {
            // Cancel immediate JVM exit so Swing windows, workers, and MySQL cleanup finish cleanly.
            response.cancelQuit();
            if (!quitRequested.compareAndSet(false, true)) {
                return;
            }
            SwingUtilities.invokeLater(() -> {
                boolean dispatched = false;
                for (Frame frame : Frame.getFrames()) {
                    if (frame.isDisplayable()
                            && (frame instanceof LoginFrame || frame instanceof BaseDashboardFrame)) {
                        frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
                        dispatched = true;
                        break;
                    }
                }
                if (!dispatched) {
                    new Thread(onFinalExit, "AppShutdown").start();
                }
            });
        });
    }
}
