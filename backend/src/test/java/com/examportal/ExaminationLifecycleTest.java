package com.examportal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.examportal.notification.NotificationService;
import com.examportal.notification.OutgoingMail;
import com.fasterxml.jackson.databind.JsonNode;

class ExaminationLifecycleTest extends IntegrationTest {

    @Autowired
    private NotificationService notifications;

    @Test
    void fullLifecycleFromDraftToPublishedResults() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        Account classmate = newStudent();
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        String exam = "/examinations/" + examId;

        // Draft: no slots yet, and the lifecycle cannot skip a step.
        ok(post(examiner.session(), "/slots/create", slotBody(examId)), 400);
        ok(patch(admin, exam + "/status", Map.of("status", "booking_open")), 400);
        ok(patch(admin, exam + "/status", Map.of("status", "nonsense")), 400);

        long clarity = ok(post(admin, "/rubrics/create", Map.of("examination_id", examId,
                "criterion_name", "Clarity", "max_marks", 30, "weightage", 60)), 201).at("/rubric_info/id").asLong();
        long depth = ok(post(admin, "/rubrics/create", Map.of("examination_id", examId,
                "criterion_name", "Depth", "max_marks", 20, "weightage", 40)), 201).at("/rubric_info/id").asLong();
        assertThat(get(examiner.session(), "/rubrics/examination/" + examId).json().get("rubrics")).hasSize(2);

        // Slot creation.
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 1);
        long spareSlotId = newSlot(examiner.session(), examId, 5);
        ok(post(examiner.session(), "/slots/create", Map.of("examination_id", examId, "date", "2030-01-01",
                "start_time", "11:00", "end_time", "10:00")), 400);
        JsonNode slot = ok(patch(examiner.session(), "/slots/" + slotId, Map.of("max_capacity", 1)), 200);
        assertThat(slot.at("/slot_info/meeting_link").asText()).isEqualTo("https://meet.example.com/AbC-Case");
        assertThat(slot.at("/slot_info/start_time").asText()).isEqualTo("09:00:00");
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 400);
        assertThat(get(student.session(), "/examinations/all").json().get("examinations").toString())
                .doesNotContain("\"id\":" + examId + ",");

        // Booking.
        moveTo(admin, examId, "booking_open");
        ok(patch(examiner.session(), "/slots/" + slotId, Map.of("max_capacity", 9)), 400);
        long bookingId = ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201)
                .at("/booking_info/id").asLong();
        assertThat(slotState(admin, examId, slotId).get("status").asText()).isEqualTo("full");
        ok(post(classmate.session(), "/bookings/create", Map.of("slot_id", slotId)), 400);
        ok(post(student.session(), "/bookings/create", Map.of("slot_id", spareSlotId)), 400);
        ok(get(classmate.session(), "/bookings/" + bookingId), 403);
        ok(patch(classmate.session(), "/bookings/" + bookingId, Map.of("status", "cancelled")), 403);

        // Cancelling frees the seat, and the student can book again.
        ok(patch(student.session(), "/bookings/" + bookingId, Map.of("status", "cancelled")), 200);
        ok(patch(student.session(), "/bookings/" + bookingId, Map.of("status", "cancelled")), 400);
        assertThat(slotState(admin, examId, slotId).get("available_seats").asInt()).isEqualTo(1);
        assertThat(get(examiner.session(), "/evaluations/pending").json().get("evaluations")).isEmpty();
        long rebookedId = ok(post(student.session(), "/bookings/create", Map.of("slot_id", spareSlotId)), 201)
                .at("/booking_info/id").asLong();
        assertThat(rebookedId).isEqualTo(bookingId);

        // An admin moves the booking to another slot.
        ok(post(admin, "/bookings/" + bookingId + "/reschedule", Map.of("slot_id", spareSlotId)), 400);
        ok(post(admin, "/bookings/" + bookingId + "/reschedule", Map.of("slot_id", slotId)), 200);
        assertThat(slotState(admin, examId, slotId).get("available_seats").asInt()).isZero();
        assertThat(slotState(admin, examId, spareSlotId).get("available_seats").asInt()).isEqualTo(5);

        JsonNode booked = ok(get(examiner.session(), "/slots/examination/" + examId + "/booked_students"), 200);
        assertThat(booked.get("students")).hasSize(1);
        assertThat(booked.at("/students/0/email").asText()).isEqualTo(student.email());

        // Evaluation.
        moveTo(admin, examId, "closed");
        ok(post(classmate.session(), "/bookings/create", Map.of("slot_id", spareSlotId)), 400);
        assertThat(get(examiner.session(), "/evaluations/pending").json().get("evaluations")).hasSize(1);
        // With rubrics, every criterion is scored within its own maximum and the total is their sum.
        ok(post(examiner.session(), "/evaluations/create", Map.of("booking_id", bookingId, "total_marks", 40)),
                400);
        ok(post(examiner.session(), "/evaluations/create", evaluationBody(bookingId, clarity, 31, depth, 10)), 400);
        ok(post(examiner.session(), "/evaluations/create", evaluationBody(bookingId, clarity, -1, depth, 10)), 400);
        ok(post(examiner.session(), "/evaluations/create", Map.of("booking_id", bookingId,
                "scores", List.of(Map.of("rubric_id", clarity, "marks", 25)))), 400);
        JsonNode evaluation = ok(post(examiner.session(), "/evaluations/create",
                evaluationBody(bookingId, clarity, 25, depth, 17.5)), 201);
        assertThat(evaluation.at("/evaluation_info/status").asText()).isEqualTo("submitted");
        assertThat(evaluation.at("/evaluation_info/total_marks").decimalValue()).isEqualByComparingTo("42.5");
        assertThat(evaluation.at("/evaluation_info/remarks").asText()).isEqualTo("Well Explained");
        assertThat(evaluation.at("/evaluation_info/scores")).hasSize(2);
        ok(post(examiner.session(), "/evaluations/create", Map.of("booking_id", bookingId, "total_marks", 10)),
                400);
        assertThat(get(student.session(), "/bookings/" + bookingId).json().at("/booking_info/status").asText())
                .isEqualTo("completed");

        // Results stay hidden from the student until they are published.
        ok(post(admin, exam + "/publish_results", null), 400);
        moveTo(admin, examId, "completed");
        assertThat(exportCsv(student.session())).contains("Test examination").doesNotContain("42.5");
        assertThat(get(student.session(), "/evaluations/mine").json().get("results")).isEmpty();
        ok(post(admin, exam + "/publish_results", null), 200);
        JsonNode result = ok(get(student.session(), "/evaluations/mine"), 200).at("/results/0");
        assertThat(result.get("remarks").asText()).isEqualTo("Well Explained");
        assertThat(result.get("total_marks").decimalValue()).isEqualByComparingTo("42.5");
        assertThat(result.at("/scores/1/criterion_name").asText()).isEqualTo("Depth");
        assertThat(get(classmate.session(), "/evaluations/mine").json().get("results")).isEmpty();
        assertThat(get(admin, exam).json().at("/examination_info/results_published").asBoolean()).isTrue();
        assertThat(exportCsv(student.session())).contains("42.50").contains("Test Examiner");

        JsonNode summary = ok(get(student.session(), "/summary/bookings"), 200).get("bookings_summary");
        assertThat(summary.get("total_bookings").asInt()).isEqualTo(1);
        assertThat(summary.get("completed_bookings").asInt()).isEqualTo(1);

        JsonNode audit = ok(get(admin, "/audit/logs?action=EVALUATION_SUBMITTED&size=1"), 200);
        assertThat(audit.at("/logs/0/actor_email").asText()).isEqualTo(examiner.email());
    }

    @Test
    void reassigningTheExaminerHandsOverSlotsAndPendingEvaluations() throws Exception {
        Cookie admin = adminSession();
        Account first = newExaminer(admin);
        Account second = newExaminer(admin);
        Account student = newStudent();
        long examId = newExamination(admin, newCourse(admin), first.id());
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(first.session(), examId, 2);
        moveTo(admin, examId, "booking_open");
        long bookingId = ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201)
                .at("/booking_info/id").asLong();

        ok(patch(admin, "/examinations/" + examId + "/assign_examiner", Map.of("examiner_id", student.id())), 404);
        ok(patch(admin, "/examinations/" + examId + "/assign_examiner", Map.of("examiner_id", second.id())), 200);

        ok(get(first.session(), "/examinations/" + examId), 404);
        assertThat(get(first.session(), "/evaluations/pending").json().get("evaluations")).isEmpty();
        assertThat(get(second.session(), "/evaluations/pending").json().get("evaluations")).hasSize(1);
        ok(post(first.session(), "/evaluations/create", Map.of("booking_id", bookingId, "total_marks", 10)), 403);
        ok(post(second.session(), "/evaluations/create", Map.of("booking_id", bookingId, "total_marks", 10)), 201);
    }

    @Test
    void examinationTimelineIsValidated() throws Exception {
        Cookie admin = adminSession();
        long courseId = newCourse(admin);
        Map<String, Object> body = Map.of("course_id", courseId, "name", "Bad timeline", "duration", 30,
                "max_marks", 10, "slot_creation_start", "2030-01-01 10:00", "slot_creation_end", "2030-01-05 10:00",
                "slot_booking_start", "2030-01-04 10:00", "slot_booking_end", "2030-01-10 10:00");
        ok(post(admin, "/examinations/create", body), 400);

        Account examiner = newExaminer(admin);
        long examId = newExamination(admin, courseId, examiner.id());
        ok(patch(admin, "/examinations/" + examId, Map.of("slot_booking_end", "2000-01-01 00:00")), 400);
        ok(patch(admin, "/examinations/" + examId, Map.of("slot_booking_end", "not a date")), 400);
        ok(patch(admin, "/examinations/" + examId, Map.of("name", "Renamed", "duration", 45)), 200);
        JsonNode updated = get(admin, "/examinations/" + examId).json().get("examination_info");
        assertThat(updated.get("name").asText()).isEqualTo("Renamed");
        assertThat(updated.get("duration").asInt()).isEqualTo(45);
    }

    @Test
    void courseCacheReflectsWrites() throws Exception {
        Cookie admin = adminSession();
        long courseId = newCourse(admin);
        assertThat(get(admin, "/courses/" + courseId).json().at("/course_info/name").asText())
                .isEqualTo("Test course");
        ok(patch(admin, "/courses/" + courseId, Map.of("name", "Renamed course", "status", "inactive")), 200);
        JsonNode course = get(admin, "/courses/" + courseId).json().get("course_info");
        assertThat(course.get("name").asText()).isEqualTo("Renamed course");
        assertThat(course.get("status").asText()).isEqualTo("inactive");
        assertThat(get(admin, "/courses/all").json().get("courses").toString()).contains("Renamed course");

        ok(call(admin, org.springframework.http.HttpMethod.DELETE, "/courses/" + courseId, null), 200);
        ok(get(admin, "/courses/" + courseId), 404);
    }

    @Test
    void reminderAndReportEmailsAreBuiltFromBookings() throws Exception {
        Cookie admin = adminSession();
        Account examiner = newExaminer(admin);
        Account student = newStudent();
        long examId = newExamination(admin, newCourse(admin), examiner.id());
        ok(patch(admin, "/examinations/" + examId, Map.of("instructions", "Bring your lab record.")), 200);
        moveTo(admin, examId, "slot_creation");
        long slotId = newSlot(examiner.session(), examId, 2);
        moveTo(admin, examId, "booking_open");
        long bookingId = ok(post(student.session(), "/bookings/create", Map.of("slot_id", slotId)), 201)
                .at("/booking_info/id").asLong();

        LocalDate slotDate = LocalDate.now(clock).plusDays(3);
        List<OutgoingMail> reminders = notifications.buildDailyReminders(slotDate);
        OutgoingMail mine = reminders.stream().filter(mail -> mail.to().equals(student.email())).findFirst()
                .orElseThrow();
        assertThat(mine.html()).contains("Hello <span>Test Student</span>").contains("Test examination")
                .contains("09:00 - 10:00").contains("Test Examiner").contains("Bring your lab record.");
        assertThat(notifications.buildDailyReminders(slotDate.plusDays(30)))
                .noneMatch(mail -> mail.to().equals(student.email()));

        ok(post(examiner.session(), "/evaluations/create", Map.of("booking_id", bookingId, "total_marks", 30)), 201);
        OutgoingMail report = notifications.buildMonthlyReport(YearMonth.from(slotDate)).orElseThrow();
        assertThat(report.to()).isEqualTo(ADMIN_EMAIL);
        assertThat(report.html()).contains("Most active examiners").contains(examiner.email());
    }

    private static Map<String, Object> slotBody(long examId) {
        return Map.of("examination_id", examId, "date", "2030-01-01", "start_time", "09:00", "end_time", "10:00");
    }

    private static Map<String, Object> evaluationBody(long bookingId, long firstRubric, double firstMarks,
            long secondRubric, double secondMarks) {
        return Map.of("booking_id", bookingId, "remarks", "Well Explained", "scores", List.of(
                Map.of("rubric_id", firstRubric, "marks", firstMarks),
                Map.of("rubric_id", secondRubric, "marks", secondMarks)));
    }

    private JsonNode slotState(Cookie session, long examId, long slotId) throws Exception {
        for (JsonNode slot : get(session, "/slots/examination/" + examId).json().get("slots")) {
            if (slot.get("id").asLong() == slotId) {
                return slot;
            }
        }
        throw new AssertionError("Slot " + slotId + " not listed");
    }

    private String exportCsv(Cookie student) throws Exception {
        String taskId = ok(get(student, "/summary/export"), 202).get("task_id").asText();
        for (int attempt = 0; attempt < 50; attempt++) {
            Response response = get(student, "/summary/export/" + taskId);
            assertThat(response.status()).isEqualTo(200);
            if (response.json() == null) {
                return response.text();
            }
            assertThat(response.json().get("state").asText()).isEqualTo("PENDING");
            Thread.sleep(100);
        }
        throw new AssertionError("Export did not finish");
    }
}
