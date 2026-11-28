package com.campusbooking;

import com.campusbooking.util.BackgroundTaskTracker;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Repeatable non-GUI check verifying BackgroundTaskTracker shutdown behavior.
 */
public class ShutdownCheck {

    public static void main(String[] args) throws InterruptedException {
        boolean allPassed = true;

        // 1. Delayed tracked task: shutdown must wait until it finishes, and reject new tasks.
        BackgroundTaskTracker tracker = new BackgroundTaskTracker();
        CountDownLatch taskStarted = new CountDownLatch(1);
        AtomicBoolean taskFinished = new AtomicBoolean(false);

        if (!tracker.tryEnter()) {
            throw new IllegalStateException("Expected tryEnter() to succeed before shutdown.");
        }

        Thread delayedWorker = new Thread(() -> {
            taskStarted.countDown();
            try {
                Thread.sleep(300);
                taskFinished.set(true);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                tracker.exit();
            }
        }, "DelayedTask");
        delayedWorker.start();

        if (!taskStarted.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Delayed worker did not start in time.");
        }

        AtomicBoolean shutdownReturnedEarly = new AtomicBoolean(false);
        Thread shutdownThread = new Thread(() -> {
            tracker.beginShutdownAndAwait();
            if (!taskFinished.get()) {
                shutdownReturnedEarly.set(true);
            }
        }, "ShutdownAwaiter");
        shutdownThread.start();

        // Give shutdownThread a moment to enter beginShutdownAndAwait().
        Thread.sleep(50);
        boolean rejectedDuringShutdown = !tracker.tryEnter();
        allPassed &= report("Rejects new task once shutdown begins", rejectedDuringShutdown);

        delayedWorker.join(5_000);
        shutdownThread.join(5_000);
        allPassed &= report("Shutdown waited for delayed task to finish",
                !delayedWorker.isAlive()
                        && !shutdownThread.isAlive()
                        && taskFinished.get()
                        && !shutdownReturnedEarly.get()
                        && tracker.getActiveCount() == 0);

        // 2. Failing tracked task: shutdown must still complete cleanly.
        BackgroundTaskTracker failTracker = new BackgroundTaskTracker();
        if (!failTracker.tryEnter()) {
            throw new IllegalStateException("Expected tryEnter() to succeed on fresh tracker.");
        }
        Thread failingWorker = new Thread(() -> {
            try {
                Thread.sleep(100);
                throw new RuntimeException("Simulated write failure");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                failTracker.exit();
            }
        }, "FailingTask");
        failingWorker.setUncaughtExceptionHandler((t, ex) -> {
            // Expected simulated failure
        });
        failingWorker.start();

        Thread failShutdownThread = new Thread(failTracker::beginShutdownAndAwait, "FailShutdownAwaiter");
        failShutdownThread.start();

        failingWorker.join(5_000);
        failShutdownThread.join(5_000);
        allPassed &= report("Shutdown completes even when a tracked task fails",
                !failingWorker.isAlive()
                        && !failShutdownThread.isAlive()
                        && failTracker.getActiveCount() == 0);

        if (!allPassed) {
            throw new IllegalStateException("One or more ShutdownCheck assertions failed.");
        }
    }

    private static boolean report(String label, boolean passed) {
        System.out.println((passed ? "PASS" : "FAIL") + ": " + label);
        return passed;
    }
}
