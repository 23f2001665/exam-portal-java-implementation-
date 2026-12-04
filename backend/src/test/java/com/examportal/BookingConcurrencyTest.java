package com.examportal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.examportal.booking.BookingService;
import com.examportal.common.ApiException;
import com.examportal.security.AuthUser;
import com.examportal.user.UserRole;
import com.fasterxml.jackson.databind.JsonNode;

class BookingConcurrencyTest extends IntegrationTest {

    private static final int CAPACITY = 3;
    private static final int STUDENTS = 12;

    @Autowired
    private BookingService bookingService;

    @Test
    void simultaneousBookingsNeverExceedTheSlotCapacity() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, CAPACITY);
        moveTo(admin, examId, "booking_open");

        List<AuthUser> students = new ArrayList<>();
        for (int i = 0; i < STUDENTS; i++) {
            Account account = newStudent();
            students.add(new AuthUser(account.id(), account.email(), UserRole.STUDENT));
        }

        List<Boolean> outcomes = runTogether(students.stream()
                .<Callable<Boolean>>map(student -> () -> tryToBook(student, slotId))
                .toList());

        assertThat(outcomes).filteredOn(Boolean::booleanValue).hasSize(CAPACITY);
        JsonNode slot = get(admin, "/slots/examination/" + examId).json().at("/slots/0");
        assertThat(slot.get("available_seats").asInt()).isZero();
        assertThat(slot.get("status").asText()).isEqualTo("full");
        assertThat(get(admin, "/bookings/examination/" + examId).json().get("bookings")).hasSize(CAPACITY);
    }

    @Test
    void oneStudentBookingTwoSlotsAtOnceGetsExactlyOneBooking() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        moveTo(admin, examId, "slot_creation");
        long firstSlot = newSlot(examiner.session(), examId, 5);
        long secondSlot = newSlot(examiner.session(), examId, 5);
        moveTo(admin, examId, "booking_open");
        Account account = newStudent();
        AuthUser student = new AuthUser(account.id(), account.email(), UserRole.STUDENT);

        List<Boolean> outcomes = runTogether(List.of(
                () -> tryToBook(student, firstSlot),
                () -> tryToBook(student, secondSlot)));

        assertThat(outcomes).filteredOn(Boolean::booleanValue).hasSize(1);
        int seatsLeft = 0;
        for (JsonNode slot : get(admin, "/slots/examination/" + examId).json().get("slots")) {
            seatsLeft += slot.get("available_seats").asInt();
        }
        assertThat(seatsLeft).isEqualTo(9);
        assertThat(get(account.session(), "/bookings/all").json().get("bookings")).hasSize(1);
        ok(post(account.session(), "/bookings/create", Map.of("slot_id", firstSlot)), 400);
    }

    private boolean tryToBook(AuthUser student, long slotId) {
        try {
            bookingService.create(student, slotId);
            return true;
        } catch (ApiException | org.springframework.dao.DataIntegrityViolationException rejected) {
            return false;
        }
    }

    /** Starts every task at the same instant and waits for all of them. */
    private static List<Boolean> runTogether(List<Callable<Boolean>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<Boolean> outcomes = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                outcomes.add(future.get());
            }
            return outcomes;
        }
    }
}
