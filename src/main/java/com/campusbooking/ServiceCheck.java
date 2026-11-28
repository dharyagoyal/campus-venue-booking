package com.campusbooking;

import com.campusbooking.dao.BookingDao;
import com.campusbooking.dao.EventDao;
import com.campusbooking.dao.UserDao;
import com.campusbooking.dao.VenueDao;
import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.CapacityExceededException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.exception.InvalidBookingException;
import com.campusbooking.exception.SlotClashException;
import com.campusbooking.exception.UnauthorizedActionException;
import com.campusbooking.model.Admin;
import com.campusbooking.model.Booking;
import com.campusbooking.model.BookingStatus;
import com.campusbooking.model.CampusEvent;
import com.campusbooking.model.ClubLead;
import com.campusbooking.model.Faculty;
import com.campusbooking.model.User;
import com.campusbooking.model.Venue;
import com.campusbooking.model.VenueType;
import com.campusbooking.service.BookingService;
import com.campusbooking.service.EventService;
import com.campusbooking.service.PendingRequestMonitor;
import com.campusbooking.service.VenueService;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Integration check for Phase 4 & 6A: VenueService, EventService, BookingService,
 * transaction concurrency, and PendingRequestMonitor.
 */
public class ServiceCheck {

    private static boolean allPassed = true;

    public static void main(String[] args) {
        UserDao userDao = new UserDao();
        VenueDao venueDao = new VenueDao();
        EventDao eventDao = new EventDao();
        BookingDao bookingDao = new BookingDao();

        VenueService venueService = new VenueService(userDao, venueDao, bookingDao);
        EventService eventService = new EventService(userDao, eventDao, bookingDao);
        BookingService bookingService = new BookingService(userDao, venueDao, eventDao, bookingDao);

        String suffix = String.valueOf(System.currentTimeMillis());
        List<Integer> createdBookingIds = new ArrayList<>();
        List<Integer> createdEventIds = new ArrayList<>();
        List<Integer> createdVenueIds = new ArrayList<>();
        List<Integer> createdUserIds = new ArrayList<>();

        PendingRequestMonitor monitor = null;

        try {
            User admin1 = userDao.save(new Admin("Admin1 " + suffix, "adm1_" + suffix + "@test.edu", "DUMMY_HASH"));
            createdUserIds.add(admin1.getId());
            User admin2 = userDao.save(new Admin("Admin2 " + suffix, "adm2_" + suffix + "@test.edu", "DUMMY_HASH"));
            createdUserIds.add(admin2.getId());
            User lead = userDao.save(new ClubLead("Lead " + suffix, "lead_" + suffix + "@test.edu", "DUMMY_HASH"));
            createdUserIds.add(lead.getId());
            User faculty = userDao.save(new Faculty("Faculty " + suffix, "fac_" + suffix + "@test.edu", "DUMMY_HASH"));
            createdUserIds.add(faculty.getId());

            // === VenueService rules ===
            expectException("Non-ADMIN cannot create venue", UnauthorizedActionException.class,
                    () -> venueService.createVenue(lead.getId(), "Nope " + suffix, VenueType.LAB, 30));
            expectException("Reject blank venue name", InvalidBookingException.class,
                    () -> venueService.createVenue(admin1.getId(), "   ", VenueType.LAB, 30));
            expectException("Reject too-long venue name", InvalidBookingException.class,
                    () -> venueService.createVenue(admin1.getId(), "V".repeat(101), VenueType.LAB, 30));
            expectException("Reject non-positive venue capacity", InvalidBookingException.class,
                    () -> venueService.createVenue(admin1.getId(), "ZeroCap " + suffix, VenueType.LAB, 0));

            Venue hall = venueService.createVenue(admin1.getId(), "ServiceHall " + suffix, VenueType.SEMINAR_HALL, 100);
            createdVenueIds.add(hall.getId());
            Venue spareVenue = venueService.createVenue(admin1.getId(), "SpareLab " + suffix, VenueType.LAB, 40);
            createdVenueIds.add(spareVenue.getId());

            expectException("Reject duplicate venue name", InvalidBookingException.class,
                    () -> venueService.createVenue(admin1.getId(), "ServiceHall " + suffix, VenueType.LAB, 50));
            expectException("Non-ADMIN cannot update venue", UnauthorizedActionException.class,
                    () -> venueService.updateVenue(faculty.getId(), spareVenue.getId(),
                            "SpareLab " + suffix, VenueType.LAB, 45));
            expectException("Non-ADMIN cannot delete venue", UnauthorizedActionException.class,
                    () -> venueService.deleteVenue(lead.getId(), spareVenue.getId()));

            // === EventService rules ===
            expectException("ADMIN cannot create event", UnauthorizedActionException.class,
                    () -> eventService.createEvent(admin1.getId(), "Admin Event", "No", 20));
            expectException("Reject blank event title", InvalidBookingException.class,
                    () -> eventService.createEvent(lead.getId(), "  ", "Desc", 20));
            expectException("Reject too-long event title", InvalidBookingException.class,
                    () -> eventService.createEvent(lead.getId(), "E".repeat(151), "Desc", 20));
            expectException("Reject non-positive expected attendees", InvalidBookingException.class,
                    () -> eventService.createEvent(lead.getId(), "Zero Attendees", "Desc", 0));

            CampusEvent leadEvent = eventService.createEvent(lead.getId(), "Lead Event " + suffix, "Tech", 80);
            createdEventIds.add(leadEvent.getId());
            CampusEvent hugeEvent = eventService.createEvent(lead.getId(), "Huge Event " + suffix, "Big", 150);
            createdEventIds.add(hugeEvent.getId());
            CampusEvent facultyEvent = eventService.createEvent(faculty.getId(), "Fac Event " + suffix, "Talk", 40);
            createdEventIds.add(facultyEvent.getId());
            CampusEvent spareEvent = eventService.createEvent(lead.getId(), "Spare Event " + suffix, "Temp", 20);
            createdEventIds.add(spareEvent.getId());

            expectException("Non-organizer cannot update event", UnauthorizedActionException.class,
                    () -> eventService.updateEvent(faculty.getId(), leadEvent.getId(), "Hijack", "No", 50));
            expectException("Non-organizer cannot delete event", UnauthorizedActionException.class,
                    () -> eventService.deleteEvent(faculty.getId(), spareEvent.getId()));

            LocalDateTime futureDay = LocalDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0);

            // === BookingService rules ===
            expectException("Admin cannot request booking", UnauthorizedActionException.class,
                    () -> bookingService.requestBooking(admin1.getId(), leadEvent.getId(), hall.getId(),
                            futureDay, futureDay.plusHours(2)));
            expectException("Faculty cannot request booking for ClubLead's event", UnauthorizedActionException.class,
                    () -> bookingService.requestBooking(faculty.getId(), leadEvent.getId(), hall.getId(),
                            futureDay, futureDay.plusHours(2)));
            expectException("Reject past start time", InvalidBookingException.class,
                    () -> bookingService.requestBooking(lead.getId(), leadEvent.getId(), hall.getId(),
                            LocalDateTime.now().minusHours(2), LocalDateTime.now().plusHours(1)));
            expectException("Reject end <= start", InvalidBookingException.class,
                    () -> bookingService.requestBooking(lead.getId(), leadEvent.getId(), hall.getId(),
                            futureDay, futureDay));
            expectException("Reject attendees > venue capacity", CapacityExceededException.class,
                    () -> bookingService.requestBooking(lead.getId(), hugeEvent.getId(), hall.getId(),
                            futureDay, futureDay.plusHours(2)));

            Booking b1 = bookingService.requestBooking(
                    lead.getId(), leadEvent.getId(), hall.getId(), futureDay, futureDay.plusHours(2));
            createdBookingIds.add(b1.getId());

            // Venue & Event restrictions while active future booking exists
            expectException("Reject venue capacity reduction below active booking attendees",
                    CapacityExceededException.class,
                    () -> venueService.updateVenue(admin1.getId(), hall.getId(),
                            hall.getName(), VenueType.SEMINAR_HALL, 70));
            expectException("Reject venue type change while active future booking exists",
                    InvalidBookingException.class,
                    () -> venueService.updateVenue(admin1.getId(), hall.getId(),
                            hall.getName(), VenueType.AUDITORIUM, 100));
            expectException("Reject event edit while active future booking exists",
                    InvalidBookingException.class,
                    () -> eventService.updateEvent(lead.getId(), leadEvent.getId(),
                            "Edited Title", "Tech", 60));

            expectException("ClubLead cannot approve booking", UnauthorizedActionException.class,
                    () -> bookingService.approve(lead.getId(), b1.getId(), "No permission"));
            expectException("Faculty cannot reject booking", UnauthorizedActionException.class,
                    () -> bookingService.reject(faculty.getId(), b1.getId(), "No permission"));
            expectException("Reject requires non-blank remarks", InvalidBookingException.class,
                    () -> bookingService.reject(admin1.getId(), b1.getId(), "   "));

            Booking bOverlap = bookingService.requestBooking(
                    faculty.getId(), facultyEvent.getId(), hall.getId(),
                    futureDay.plusHours(1), futureDay.plusHours(3));
            createdBookingIds.add(bOverlap.getId());
            check("Overlapping PENDING requests allowed", bOverlap.getStatus() == BookingStatus.PENDING);

            Booking approvedB1 = bookingService.approve(admin1.getId(), b1.getId(), "Approved");
            check("Approve sets status APPROVED", approvedB1.getStatus() == BookingStatus.APPROVED);

            expectException("Cannot approve already APPROVED booking", InvalidBookingException.class,
                    () -> bookingService.approve(admin1.getId(), b1.getId(), "Again"));
            expectException("Cannot reject already APPROVED booking", InvalidBookingException.class,
                    () -> bookingService.reject(admin1.getId(), b1.getId(), "Too late"));
            expectException("Clash rejected at approval", SlotClashException.class,
                    () -> bookingService.approve(admin1.getId(), bOverlap.getId(), "Should clash"));
            expectException("Clash rejected at request time", SlotClashException.class,
                    () -> bookingService.requestBooking(faculty.getId(), facultyEvent.getId(), hall.getId(),
                            futureDay.plusMinutes(30), futureDay.plusHours(2)));

            Booking backToBack = bookingService.requestBooking(
                    faculty.getId(), facultyEvent.getId(), hall.getId(),
                    futureDay.plusHours(2), futureDay.plusHours(4));
            createdBookingIds.add(backToBack.getId());
            Booking approvedB2B = bookingService.approve(admin1.getId(), backToBack.getId(), "Back-to-back OK");
            check("Back-to-back booking approved", approvedB2B.getStatus() == BookingStatus.APPROVED);

            Booking bReject = bookingService.requestBooking(
                    lead.getId(), leadEvent.getId(), hall.getId(),
                    futureDay.plusDays(1), futureDay.plusDays(1).plusHours(2));
            createdBookingIds.add(bReject.getId());
            Booking rejected = bookingService.reject(admin1.getId(), bReject.getId(), "Room maintenance");
            check("Reject sets status REJECTED", rejected.getStatus() == BookingStatus.REJECTED);

            expectException("Cannot cancel REJECTED booking", InvalidBookingException.class,
                    () -> bookingService.cancel(lead.getId(), bReject.getId()));
            expectException("Non-organizer cannot cancel booking", UnauthorizedActionException.class,
                    () -> bookingService.cancel(faculty.getId(), approvedB1.getId()));

            Booking cancelled = bookingService.cancel(lead.getId(), approvedB1.getId());
            check("Organizer can cancel APPROVED booking before start",
                    cancelled.getStatus() == BookingStatus.CANCELLED);

            // Venue & Event delete rules with booking history vs. without history
            expectException("Cannot delete venue with booking history", InvalidBookingException.class,
                    () -> venueService.deleteVenue(admin1.getId(), hall.getId()));
            expectException("Cannot delete event with booking history", InvalidBookingException.class,
                    () -> eventService.deleteEvent(lead.getId(), leadEvent.getId()));

            venueService.deleteVenue(admin1.getId(), spareVenue.getId());
            createdVenueIds.remove(spareVenue.getId());
            check("Delete venue without booking history succeeds",
                    venueDao.findById(spareVenue.getId()).isEmpty());

            eventService.deleteEvent(lead.getId(), spareEvent.getId());
            createdEventIds.remove(spareEvent.getId());
            check("Delete event without booking history succeeds",
                    eventDao.findById(spareEvent.getId()).isEmpty());

            // === Phase 6B service fixes: remarks limit, blank remarks/description, minute truncation ===
            expectException("Reject description exceeding 65,535 UTF-8 bytes", InvalidBookingException.class,
                    () -> eventService.createEvent(lead.getId(), "Long Desc " + suffix, "A".repeat(65_536), 10));

            CampusEvent blankDescEvent = eventService.createEvent(lead.getId(), "Blank Desc " + suffix, "   ", 15);
            createdEventIds.add(blankDescEvent.getId());
            check("Blank event description stored as null",
                    blankDescEvent.getDescription() == null
                            && eventDao.findById(blankDescEvent.getId())
                                    .map(e -> e.getDescription() == null)
                                    .orElse(false));

            LocalDateTime withSecondsStart = futureDay.plusDays(2).withSecond(45).withNano(123_456_789);
            LocalDateTime withSecondsEnd = withSecondsStart.plusHours(2).withSecond(30).withNano(987_654_321);
            Booking truncatedBooking = bookingService.requestBooking(
                    lead.getId(), blankDescEvent.getId(), hall.getId(), withSecondsStart, withSecondsEnd);
            createdBookingIds.add(truncatedBooking.getId());
            check("requestBooking truncates start and end to whole minutes",
                    truncatedBooking.getStartTime().getSecond() == 0
                            && truncatedBooking.getStartTime().getNano() == 0
                            && truncatedBooking.getEndTime().getSecond() == 0
                            && truncatedBooking.getEndTime().getNano() == 0);

            expectException("Approve rejects remarks > 255 characters", InvalidBookingException.class,
                    () -> bookingService.approve(admin1.getId(), truncatedBooking.getId(), "R".repeat(256)));
            expectException("Reject rejects remarks > 255 characters", InvalidBookingException.class,
                    () -> bookingService.reject(admin1.getId(), truncatedBooking.getId(), "R".repeat(256)));

            Booking approvedBlankRemarks = bookingService.approve(admin1.getId(), truncatedBooking.getId(), "   ");
            check("Approve stores blank optional remarks as null",
                    approvedBlankRemarks.getRemarks() == null
                            && bookingDao.findById(truncatedBooking.getId())
                                    .map(b -> b.getRemarks() == null)
                                    .orElse(false));

            // === 20 rounds: two admins approving overlapping bookings ===
            boolean approvalRacePassed = true;
            for (int round = 1; round <= 20; round++) {
                LocalDateTime slotStart = futureDay.plusDays(10 + round);
                LocalDateTime slotEnd = slotStart.plusHours(2);

                Booking r1 = bookingService.requestBooking(
                        lead.getId(), leadEvent.getId(), hall.getId(), slotStart, slotEnd);
                createdBookingIds.add(r1.getId());
                Booking r2 = bookingService.requestBooking(
                        faculty.getId(), facultyEvent.getId(), hall.getId(),
                        slotStart.plusMinutes(30), slotEnd.plusMinutes(30));
                createdBookingIds.add(r2.getId());

                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch startGate = new CountDownLatch(1);
                AtomicInteger successes = new AtomicInteger(0);
                AtomicInteger clashes = new AtomicInteger(0);
                AtomicReference<Throwable> unexpected = new AtomicReference<>();

                Thread t1 = new Thread(createApprovalWorker(
                        bookingService, admin1.getId(), r1.getId(), ready, startGate, successes, clashes, unexpected));
                Thread t2 = new Thread(createApprovalWorker(
                        bookingService, admin2.getId(), r2.getId(), ready, startGate, successes, clashes, unexpected));
                t1.start();
                t2.start();

                if (!ready.await(10, TimeUnit.SECONDS)) {
                    approvalRacePassed = false;
                }
                startGate.countDown();
                t1.join(10_000);
                t2.join(10_000);

                if (t1.isAlive() || t2.isAlive() || unexpected.get() != null) {
                    approvalRacePassed = false;
                }
                Booking check1 = bookingDao.findById(r1.getId()).orElseThrow();
                Booking check2 = bookingDao.findById(r2.getId()).orElseThrow();
                int approvedCount = (check1.getStatus() == BookingStatus.APPROVED ? 1 : 0)
                        + (check2.getStatus() == BookingStatus.APPROVED ? 1 : 0);
                if (successes.get() != 1 || clashes.get() != 1 || approvedCount != 1) {
                    approvalRacePassed = false;
                }
            }
            check("20 concurrent approval rounds each produced 1 success and 1 SlotClashException", approvalRacePassed);

            // === 10 rounds: venue capacity reduction vs booking request ===
            boolean capacityRacePassed = true;
            for (int round = 1; round <= 10; round++) {
                Venue raceVenue = venueService.createVenue(
                        admin1.getId(), "RaceVenue_" + suffix + "_" + round, VenueType.SEMINAR_HALL, 100);
                createdVenueIds.add(raceVenue.getId());
                CampusEvent raceEvent = eventService.createEvent(
                        lead.getId(), "RaceEvent_" + suffix + "_" + round, "Race", 80);
                createdEventIds.add(raceEvent.getId());

                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch startGate = new CountDownLatch(1);
                AtomicReference<Booking> createdBooking = new AtomicReference<>();
                AtomicReference<Throwable> unexpected = new AtomicReference<>();

                LocalDateTime slotStart = futureDay.plusDays(40 + round);
                Thread tReduce = new Thread(() -> {
                    ready.countDown();
                    try {
                        if (!startGate.await(10, TimeUnit.SECONDS)) {
                            unexpected.compareAndSet(null, new IllegalStateException("Start gate timeout"));
                            return;
                        }
                        venueService.updateVenue(
                                admin1.getId(), raceVenue.getId(), raceVenue.getName(), VenueType.SEMINAR_HALL, 50);
                    } catch (CapacityExceededException expected) {
                        // Expected if booking won the lock first
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                    }
                });

                Thread tBook = new Thread(() -> {
                    ready.countDown();
                    try {
                        if (!startGate.await(10, TimeUnit.SECONDS)) {
                            unexpected.compareAndSet(null, new IllegalStateException("Start gate timeout"));
                            return;
                        }
                        Booking b = bookingService.requestBooking(
                                lead.getId(), raceEvent.getId(), raceVenue.getId(), slotStart, slotStart.plusHours(2));
                        createdBooking.set(b);
                    } catch (CapacityExceededException expected) {
                        // Expected if capacity reduction won the lock first
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                    }
                });

                tReduce.start();
                tBook.start();
                if (!ready.await(10, TimeUnit.SECONDS)) {
                    capacityRacePassed = false;
                }
                startGate.countDown();
                tReduce.join(10_000);
                tBook.join(10_000);
                if (createdBooking.get() != null) {
                    createdBookingIds.add(createdBooking.get().getId());
                }
                if (tReduce.isAlive() || tBook.isAlive() || unexpected.get() != null) {
                    capacityRacePassed = false;
                }

                Venue finalVenue = venueDao.findById(raceVenue.getId()).orElseThrow();
                for (Booking b : bookingDao.findByVenue(raceVenue.getId())) {
                    if ((b.getStatus() == BookingStatus.PENDING || b.getStatus() == BookingStatus.APPROVED)
                            && raceEvent.getExpectedAttendees() > finalVenue.getCapacity()) {
                        capacityRacePassed = false;
                    }
                }
            }
            check("10 concurrent venue capacity reduction vs booking rounds preserved capacity invariant",
                    capacityRacePassed);

            // === 10 rounds: event attendee increase vs booking request ===
            boolean eventRacePassed = true;
            for (int round = 1; round <= 10; round++) {
                Venue raceVenue = venueService.createVenue(
                        admin1.getId(), "EvRaceVenue_" + suffix + "_" + round, VenueType.SEMINAR_HALL, 100);
                createdVenueIds.add(raceVenue.getId());
                CampusEvent raceEvent = eventService.createEvent(
                        lead.getId(), "EvRaceEvent_" + suffix + "_" + round, "Race", 50);
                createdEventIds.add(raceEvent.getId());

                CountDownLatch ready = new CountDownLatch(2);
                CountDownLatch startGate = new CountDownLatch(1);
                AtomicReference<Booking> createdBooking = new AtomicReference<>();
                AtomicReference<Throwable> unexpected = new AtomicReference<>();

                LocalDateTime slotStart = futureDay.plusDays(60 + round);
                Thread tIncrease = new Thread(() -> {
                    ready.countDown();
                    try {
                        if (!startGate.await(10, TimeUnit.SECONDS)) {
                            unexpected.compareAndSet(null, new IllegalStateException("Start gate timeout"));
                            return;
                        }
                        eventService.updateEvent(
                                lead.getId(), raceEvent.getId(), raceEvent.getTitle(), "Race", 150);
                    } catch (InvalidBookingException expected) {
                        // Expected if booking won the lock first
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                    }
                });

                Thread tBook = new Thread(() -> {
                    ready.countDown();
                    try {
                        if (!startGate.await(10, TimeUnit.SECONDS)) {
                            unexpected.compareAndSet(null, new IllegalStateException("Start gate timeout"));
                            return;
                        }
                        Booking b = bookingService.requestBooking(
                                lead.getId(), raceEvent.getId(), raceVenue.getId(), slotStart, slotStart.plusHours(2));
                        createdBooking.set(b);
                    } catch (CapacityExceededException expected) {
                        // Expected if attendee increase won the lock first
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                    }
                });

                tIncrease.start();
                tBook.start();
                if (!ready.await(10, TimeUnit.SECONDS)) {
                    eventRacePassed = false;
                }
                startGate.countDown();
                tIncrease.join(10_000);
                tBook.join(10_000);
                if (createdBooking.get() != null) {
                    createdBookingIds.add(createdBooking.get().getId());
                }
                if (tIncrease.isAlive() || tBook.isAlive() || unexpected.get() != null) {
                    eventRacePassed = false;
                }

                CampusEvent finalEvent = eventDao.findById(raceEvent.getId()).orElseThrow();
                for (Booking b : bookingDao.findByVenue(raceVenue.getId())) {
                    if ((b.getStatus() == BookingStatus.PENDING || b.getStatus() == BookingStatus.APPROVED)
                            && finalEvent.getExpectedAttendees() > raceVenue.getCapacity()) {
                        eventRacePassed = false;
                    }
                }
            }
            check("10 concurrent event attendee increase vs booking rounds preserved capacity invariant",
                    eventRacePassed);

            // === PendingRequestMonitor check ===
            CountDownLatch monitorLatch = new CountDownLatch(1);
            AtomicInteger observedCount = new AtomicInteger(-1);
            AtomicReference<DataAccessException> monitorError = new AtomicReference<>();

            monitor = new PendingRequestMonitor(bookingDao, 100, new PendingRequestMonitor.Listener() {
                @Override
                public void onPendingCount(int pendingCount) {
                    observedCount.set(pendingCount);
                    monitorLatch.countDown();
                }

                @Override
                public void onError(DataAccessException error) {
                    monitorError.set(error);
                    monitorLatch.countDown();
                }
            });
            monitor.start();
            boolean delivered = monitorLatch.await(5, TimeUnit.SECONDS);
            monitor.stop();

            check("Monitor delivered a pending count without error",
                    delivered && monitorError.get() == null && observedCount.get() >= 0);
            check("Monitor stopped cleanly (isAlive is false)", !monitor.isAlive());

        } catch (Exception e) {
            allPassed = false;
            System.out.println("FAIL: Unexpected exception in ServiceCheck: " + e.getMessage());
            e.printStackTrace(System.out);
        } finally {
            if (monitor != null) {
                monitor.stop();
            }
            for (Integer id : createdBookingIds) {
                safeDelete("booking", id, bookingDao::delete);
            }
            for (Integer id : createdEventIds) {
                safeDelete("event", id, eventDao::delete);
            }
            for (Integer id : createdVenueIds) {
                safeDelete("venue", id, venueDao::delete);
            }
            for (Integer id : createdUserIds) {
                safeDelete("user", id, userDao::delete);
            }
            AbandonedConnectionCleanupThread.checkedShutdown();
        }

        if (!allPassed) {
            System.exit(1);
        }
    }

    private static Runnable createApprovalWorker(
            BookingService bookingService,
            int adminId,
            int bookingId,
            CountDownLatch ready,
            CountDownLatch startGate,
            AtomicInteger successes,
            AtomicInteger clashes,
            AtomicReference<Throwable> unexpected) {
        return () -> {
            ready.countDown();
            try {
                if (!startGate.await(10, TimeUnit.SECONDS)) {
                    unexpected.compareAndSet(null, new IllegalStateException("Timed out waiting for start gate."));
                    return;
                }
                bookingService.approve(adminId, bookingId, "Concurrent round");
                successes.incrementAndGet();
            } catch (SlotClashException e) {
                clashes.incrementAndGet();
            } catch (Throwable t) {
                unexpected.compareAndSet(null, t);
            }
        };
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static void expectException(
            String label,
            Class<? extends BookingException> expectedType,
            ThrowingAction action) {
        try {
            action.run();
            check(label + " (expected " + expectedType.getSimpleName() + ", but succeeded)", false);
        } catch (Exception e) {
            check(label, expectedType.isInstance(e));
            if (!expectedType.isInstance(e)) {
                System.out.println("  Actual exception: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            }
        }
    }

    private static void check(String label, boolean passed) {
        if (!passed) {
            allPassed = false;
        }
        System.out.println((passed ? "PASS" : "FAIL") + ": " + label);
    }

    @FunctionalInterface
    private interface DeleteOperation {
        boolean delete(int id) throws DataAccessException;
    }

    private static void safeDelete(String label, int id, DeleteOperation operation) {
        try {
            operation.delete(id);
        } catch (Exception e) {
            allPassed = false;
            System.err.println("Cleanup failed for " + label + " id=" + id + ": " + e.getMessage());
        }
    }
}
