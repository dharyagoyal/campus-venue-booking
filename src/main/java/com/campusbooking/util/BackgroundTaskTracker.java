package com.campusbooking.util;

/**
 * Tracks active background operations (database writes and CSV exports) so final application
 * shutdown can reject new work and wait for active work to finish before MySQL cleanup.
 */
public class BackgroundTaskTracker {

    private static final BackgroundTaskTracker APP_INSTANCE = new BackgroundTaskTracker();

    private boolean shuttingDown = false;
    private int activeCount = 0;

    public static BackgroundTaskTracker getInstance() {
        return APP_INSTANCE;
    }

    /**
     * Attempts to register a new background operation.
     *
     * @return {@code true} if registered; {@code false} if shutdown has already begun
     */
    public synchronized boolean tryEnter() {
        if (shuttingDown) {
            return false;
        }
        activeCount++;
        return true;
    }

    /**
     * Marks one background operation as finished (must be called in a {@code finally} block).
     */
    public synchronized void exit() {
        if (activeCount > 0) {
            activeCount--;
            if (activeCount == 0) {
                notifyAll();
            }
        }
    }

    /**
     * Prevents any new operations from starting.
     */
    public synchronized void beginShutdown() {
        shuttingDown = true;
    }

    /**
     * Prevents new operations and waits until all active operations complete.
     */
    public synchronized void beginShutdownAndAwait() {
        shuttingDown = true;
        while (activeCount > 0) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    public synchronized boolean isShuttingDown() {
        return shuttingDown;
    }

    public synchronized int getActiveCount() {
        return activeCount;
    }
}
