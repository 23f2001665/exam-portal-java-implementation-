package com.examportal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Base for tests that drive the real HTTP API (security filters included) against PostgreSQL.
 * Tests share one database, so each creates its own uniquely named users and courses.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ EmbeddedPostgresConfig.class, EmbeddedRedisConfig.class })
public abstract class IntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@exam.local";
    protected static final String ADMIN_PASSWORD = "Admin@123";
    protected static final String PASSWORD = "Secret@123";
    protected static final String SESSION_COOKIE = "exam_session";

    private static final DateTimeFormatter API_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected Clock clock;

    protected record Response(int status, String text, JsonNode json) {
    }

    protected record Account(long id, String email, Cookie session) {
    }

    protected Response call(Cookie session, HttpMethod method, String path, Map<String, ?> body)
            throws Exception {
        MockHttpServletRequestBuilder builder = request(method, path);
        if (session != null) {
            builder.cookie(session);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        }
        MockHttpServletResponse response = mvc.perform(builder).andReturn().getResponse();
        String text = response.getContentAsString();
        String contentType = response.getContentType();
        JsonNode json = contentType != null && contentType.contains("json") ? JSON.readTree(text) : null;
        return new Response(response.getStatus(), text, json);
    }

    protected Response get(Cookie session, String path) throws Exception {
        return call(session, HttpMethod.GET, path, null);
    }

    protected Response post(Cookie session, String path, Map<String, ?> body) throws Exception {
        return call(session, HttpMethod.POST, path, body);
    }

    protected Response patch(Cookie session, String path, Map<String, ?> body) throws Exception {
        return call(session, HttpMethod.PATCH, path, body);
    }

    /** Asserts the status and returns the JSON body. */
    protected JsonNode ok(Response response, int expectedStatus) {
        assertThat(response.status()).as(response.text()).isEqualTo(expectedStatus);
        return response.json();
    }

    /** Logs in and returns the session cookie, which the server keys its Redis-stored session by. */
    protected Cookie login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(request(HttpMethod.POST, "/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("email", email, "password", password))))
                .andReturn();
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(200);
        return result.getResponse().getCookie(SESSION_COOKIE);
    }

    protected Cookie adminSession() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected Account newStudent() throws Exception {
        String email = unique("student") + "@test.local";
        ok(post(null, "/register", Map.of("email", email, "password", PASSWORD, "first_name", "Test",
                "last_name", "Student")), 201);
        Cookie session = login(email, PASSWORD);
        return new Account(get(session, "/user_info").json().at("/user_info/id").asLong(), email, session);
    }

    protected Account newExaminer(Cookie admin) throws Exception {
        String email = unique("examiner") + "@test.local";
        JsonNode created = ok(post(admin, "/users/create_examiner", Map.of("email", email, "password", PASSWORD,
                "first_name", "Test", "last_name", "Examiner", "department", "Testing")), 201);
        return new Account(created.at("/user/id").asLong(), email, login(email, PASSWORD));
    }

    protected long newCourse(Cookie admin) throws Exception {
        return ok(post(admin, "/courses/create", Map.of("code", unique("c"), "name", "Test course")), 201)
                .at("/course/id").asLong();
    }

    /** Creates a draft examination whose slot creation window is open right now. */
    protected long newExamination(Cookie admin, long courseId, long examinerId) throws Exception {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("course_id", courseId);
        body.put("name", "Test examination");
        body.put("type", "viva");
        body.put("duration", 30);
        body.put("max_marks", 50);
        body.put("slot_creation_start", API_DATE_TIME.format(now.minusHours(1)));
        body.put("slot_creation_end", API_DATE_TIME.format(now.plusHours(1)));
        body.put("slot_booking_start", API_DATE_TIME.format(now.plusHours(2)));
        body.put("slot_booking_end", API_DATE_TIME.format(now.plusDays(2)));
        body.put("examiner_id", examinerId);
        return ok(post(admin, "/examinations/create", body), 201).at("/examination_info/id").asLong();
    }

    /**
     * Advances the examination one status at a time. Opening booking first shifts the timeline so
     * that slot creation has just ended and the booking window is open now, as an admin would.
     */
    protected void moveTo(Cookie admin, long examinationId, String... statuses) throws Exception {
        for (String status : statuses) {
            if (status.equals("booking_open")) {
                openBookingWindowNow(admin, examinationId);
            }
            ok(patch(admin, "/examinations/" + examinationId + "/status", Map.of("status", status)), 200);
        }
    }

    protected void openBookingWindowNow(Cookie admin, long examinationId) throws Exception {
        LocalDateTime now = LocalDateTime.now(clock);
        ok(patch(admin, "/examinations/" + examinationId, Map.of(
                "slot_creation_start", API_DATE_TIME.format(now.minusHours(2)),
                "slot_creation_end", API_DATE_TIME.format(now.minusMinutes(1)),
                "slot_booking_start", API_DATE_TIME.format(now.minusMinutes(1)),
                "slot_booking_end", API_DATE_TIME.format(now.plusDays(2)))), 200);
    }

    protected void setBookingWindow(Cookie admin, long examinationId, LocalDateTime start, LocalDateTime end)
            throws Exception {
        ok(patch(admin, "/examinations/" + examinationId, Map.of(
                "slot_booking_start", API_DATE_TIME.format(start),
                "slot_booking_end", API_DATE_TIME.format(end))), 200);
    }

    protected long newSlot(Cookie examiner, long examinationId, int capacity) throws Exception {
        return ok(post(examiner, "/slots/create", Map.of("examination_id", examinationId,
                "date", LocalDateTime.now(clock).plusDays(3).toLocalDate().toString(),
                "start_time", "09:00", "end_time", "10:00", "max_capacity", capacity,
                "meeting_link", "https://meet.example.com/AbC-Case")), 201)
                .at("/slot_info/id").asLong();
    }
}
