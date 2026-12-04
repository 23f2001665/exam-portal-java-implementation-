package com.examportal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

/** Booking windows, the cancellation deadline, the examiner's status step, search and the dashboards. */
class SpecRulesTest extends IntegrationTest {

    private static final DateTimeFormatter API_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Test
    void bookingIsOnlyPossibleInsideTheBookingWindow() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 3);
        moveTo(admin, examId, "booking_open");

        LocalDateTime now = LocalDateTime.now(clock);
        setBookingWindow(admin, examId, now.plusHours(1), now.plusDays(1));
        assertThat(ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 400)
                .get("error").asText()).isEqualTo("Slot booking period is not open");

        setTimeline(admin, examId, now.minusHours(3), now.minusHours(2), now.minusHours(2), now.minusHours(1));
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 400);

        openBookingWindowNow(admin, examId);
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201);
    }

    @Test
    void studentsCannotCancelAfterTheBookingDeadlineButAdminsCan() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        Account classmate = newStudent();
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 3);
        moveTo(admin, examId, "booking_open");
        long bookingId = ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201)
                .at("/booking_info/id").asLong();
        long classmateBooking = ok(post(classmate.session(), "/bookings/create", Map.of("slot_id", slotId)), 201)
                .at("/booking_info/id").asLong();

        LocalDateTime now = LocalDateTime.now(clock);
        setTimeline(admin, examId, now.minusHours(3), now.minusHours(2), now.minusHours(2), now.minusHours(1));
        assertThat(ok(patch(student.session(), "/bookings/" + bookingId, Map.of("status", "cancelled")), 400)
                .get("error").asText()).contains("booking deadline");

        ok(patch(admin, "/bookings/" + classmateBooking, Map.of("status", "cancelled")), 200);
    }

    @Test
    void theAssignedExaminerCanOnlyMarkAClosedExaminationCompleted() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account other = newExaminer(admin);
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        String status = "/examinations/" + examId + "/status";

        ok(patch(examiner.session(), status, Map.of("status", "slot_creation")), 403);
        moveTo(admin, examId, "slot_creation", "booking_open", "closed");
        ok(patch(other.session(), status, Map.of("status", "completed")), 403);
        ok(patch(examiner.session(), status, Map.of("status", "completed")), 200);
        assertThat(get(admin, "/examinations/" + examId).json().at("/examination_info/status").asText())
                .isEqualTo("completed");
    }

    @Test
    void adminsAndStudentsCanSearch() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        long courseId = newCourse(admin);
        long examId = newExamination(admin, courseId, examiner.id());
        String name = unique("Quantum");
        ok(patch(admin, "/examinations/" + examId, Map.of("name", name, "type", "practical")), 200);
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 2);
        moveTo(admin, examId, "booking_open");
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201);

        // Users by name or email, optionally narrowed by role.
        JsonNode users = ok(get(admin, "/users/all?q=" + student.email().toUpperCase()), 200).get("users");
        assertThat(users).hasSize(1);
        assertThat(get(admin, "/users/all?q=" + student.email() + "&role=examiner").json().get("users")).isEmpty();
        ok(get(admin, "/users/all?role=wizard"), 400);

        // Examinations by name, type, status and course.
        String byName = "/examinations/all?q=" + name.toLowerCase();
        assertThat(get(admin, byName).json().get("examinations")).hasSize(1);
        assertThat(get(admin, byName + "&type=viva").json().get("examinations")).isEmpty();
        assertThat(get(admin, byName + "&type=practical&status=booking_open&course_id=" + courseId)
                .json().get("examinations")).hasSize(1);
        assertThat(get(student.session(), byName).json().get("examinations")).hasSize(1);
        assertThat(get(examiner.session(), "/examinations/all?q=" + name).json().get("examinations")).hasSize(1);

        // Bookings by student or examination, and by status.
        JsonNode bookings = ok(get(admin, "/bookings/search?q=" + name), 200).get("bookings");
        assertThat(bookings).hasSize(1);
        assertThat(bookings.at("/0/student_email").asText()).isEqualTo(student.email());
        assertThat(get(admin, "/bookings/search?q=" + student.email() + "&status=cancelled").json()
                .get("bookings")).isEmpty();
        ok(get(student.session(), "/bookings/search?q=x"), 403);
    }

    @Test
    void dashboardsReportStudentAndChartData() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 2);
        moveTo(admin, examId, "booking_open");
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201);

        JsonNode summary = ok(get(student.session(), "/summary/student"), 200).get("student_summary");
        assertThat(summary.get("available_examinations").asInt()).isPositive();
        assertThat(summary.get("available_slots").asInt()).isPositive();
        assertThat(summary.get("upcoming_examinations").asInt()).isEqualTo(1);
        assertThat(summary.get("published_results").asInt()).isZero();

        JsonNode charts = ok(get(admin, "/summary/charts"), 200).get("charts");
        assertThat(charts.get("booking_trend")).hasSize(14);
        assertThat(charts.get("popular_examinations").toString()).contains("Test examination");
        assertThat(charts.get("examiner_workload")).isNotEmpty();
        ok(get(student.session(), "/summary/charts"), 403);
    }

    private void setTimeline(Cookie admin, long examId, LocalDateTime creationStart, LocalDateTime creationEnd,
            LocalDateTime bookingStart, LocalDateTime bookingEnd) throws Exception {
        ok(patch(admin, "/examinations/" + examId, Map.of(
                "slot_creation_start", API_DATE_TIME.format(creationStart),
                "slot_creation_end", API_DATE_TIME.format(creationEnd),
                "slot_booking_start", API_DATE_TIME.format(bookingStart),
                "slot_booking_end", API_DATE_TIME.format(bookingEnd))), 200);
    }
}
