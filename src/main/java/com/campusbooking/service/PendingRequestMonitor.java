package com.campusbooking.service;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.model.BookingStatus;

/**
 * Background monitor that periodically counts PENDING bookings and notifies a listener.
 */
public class PendingRequestMonitor implements Runnable {

    /**
     * Callback interface for receiving pending booking counts or database errors.
     */
    public interface Listener {
        void onPendingCount(int pendingCount);

        void onError(DataAccessException error);
    }

    private final BookingDao bookingDao;
    private final long intervalMillis;
    private final Listener listener;

    // Shared between the caller thread (start/stop/isAlive) and the monitor worker thread.
    private boolean running = false;
    private Thread workerThread;

    public PendingRequestMonitor(BookingDao bookingDao, long intervalMillis, Listener listener) {
        if (bookingDao == null) {
            throw new IllegalArgumentException("BookingDao must not be null.");
        }
        if (intervalMillis <= 0) {
            throw new IllegalArgumentException("Polling interval must be positive.");
        }
        if (listener == null) {
            throw new IllegalArgumentException("Listener must not be null.");
        }
        this.bookingDao = bookingDao;
        this.intervalMillis = intervalMillis;
        this.listener = listener;
    }

    /**
     * Starts the monitor thread if it is not already running.
     */
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        workerThread = new Thread(this, "PendingRequestMonitor");
        workerThread.start();
    }

    /**
     * Signals the monitor thread to stop, interrupts its sleep, and waits up to 5 seconds for exit.
     */
    public void stop() {
        Thread threadToJoin;
        synchronized (this) {
            if (!running) {
                return;
            }
            running = false;
            threadToJoin = workerThread;
            if (threadToJoin != null) {
                threadToJoin.interrupt();
            }
        }
        if (threadToJoin != null) {
            try {
                threadToJoin.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public synchronized boolean isAlive() {
        return workerThread != null && workerThread.isAlive();
    }

    private synchronized boolean isRunning() {
        return running;
    }

    @Override
    public void run() {
        while (isRunning() && !Thread.currentThread().isInterrupted()) {
            try {
                int pendingCount = bookingDao.countByStatus(BookingStatus.PENDING);
                listener.onPendingCount(pendingCount);
            } catch (DataAccessException e) {
                listener.onError(e);
            }

            if (!isRunning()) {
                break;
            }
            try {
                Thread.sleep(intervalMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
}
