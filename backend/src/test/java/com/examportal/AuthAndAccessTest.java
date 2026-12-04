package com.examportal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

class AuthAndAccessTest extends IntegrationTest {

    @Test
    void registerLoginAndReadOwnProfile() throws Exception {
        String email = unique("Mixed.Case") + "@Test.Local";
        JsonNode registered = ok(post(null, "/register",
                Map.of("email", "  " + email + " ", "password", PASSWORD, "first_name", " Meera ")), 201);
        assertThat(registered.at("/user_info/email").asText()).isEqualTo(email.toLowerCase());
        assertThat(registered.at("/user_info/first_name").asText()).isEqualTo("Meera");
        assertThat(registered.at("/user_info/role").asText()).isEqualTo("student");
        assertThat(registered.toString()).doesNotContain("password");

        Cookie session = login(email, PASSWORD);
        JsonNode me = ok(get(session, "/user_info"), 200);
        assertThat(me.at("/user_info/full_name").asText()).isEqualTo("Meera");
        assertThat(me.at("/user_info/is_active").asBoolean()).isTrue();

        ok(patch(session, "/user_info", Map.of("last_name", "Nair")), 200);
        assertThat(get(session, "/user_info").json().at("/user_info/full_name").asText()).isEqualTo("Meera Nair");

        ok(post(session, "/logout", Map.of()), 200);
        ok(get(session, "/user_info"), 401);
    }

    @Test
    void rejectsBadCredentialsDuplicatesAndWeakPasswords() throws Exception {
        Account student = newStudent();
        ok(post(null, "/login", Map.of("email", student.email(), "password", "wrong-password")), 401);
        ok(post(null, "/login", Map.of("email", "nobody@test.local", "password", PASSWORD)), 401);
        ok(post(null, "/login", Map.of("email", student.email())), 400);
        ok(post(null, "/register", Map.of("email", student.email(), "password", PASSWORD, "first_name", "A")), 409);
        ok(post(null, "/register", Map.of("email", unique("s") + "@test.local", "password", "123",
                "first_name", "A")), 400);
        ok(post(null, "/register", Map.of("email", "not-an-email", "password", PASSWORD, "first_name", "A")), 400);
    }

    @Test
    void unauthenticatedRequestsGetJson401() throws Exception {
        Response response = get(null, "/courses/all");
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.json().get("message").asText()).isEqualTo("Login required");
    }

    @Test
    void rolesAreEnforced() throws Exception {
        Cookie admin = adminSession();
        Account student = newStudent();
        Account examiner = newExaminer(admin);

        ok(get(student.session(), "/users/all"), 403);
        ok(get(examiner.session(), "/users/all"), 403);
        ok(get(student.session(), "/audit/logs"), 403);
        ok(post(student.session(), "/courses/create", Map.of("code", unique("x"), "name", "Nope")), 403);
        ok(post(admin, "/bookings/create", Map.of("slot_id", 1)), 403);
        ok(get(student.session(), "/summary/dashboard"), 403);

        ok(get(admin, "/users/all"), 200);
        ok(get(admin, "/summary/dashboard"), 200);
        ok(get(admin, "/summary/users"), 200);
        ok(get(admin, "/summary/examinations"), 200);
        ok(get(examiner.session(), "/summary/bookings"), 200);
    }

    @Test
    void examinerCannotSeeAnotherExaminersExamination() throws Exception {
        Cookie admin = adminSession();
        Account owner = newExaminer(admin);
        Account other = newExaminer(admin);
        long examId = newExamination(admin, newCourse(admin), owner.id());

        ok(get(owner.session(), "/examinations/" + examId), 200);
        ok(get(other.session(), "/examinations/" + examId), 404);
        ok(get(other.session(), "/rubrics/examination/" + examId), 403);
        ok(get(other.session(), "/bookings/examination/" + examId), 403);
        assertThat(get(other.session(), "/examinations/all").json().get("examinations")).isEmpty();
    }

    @Test
    void deactivatedUserLosesAccessImmediatelyAndCannotLogIn() throws Exception {
        Cookie admin = adminSession();
        Account student = newStudent();

        ok(post(admin, "/users/" + student.id() + "/deactivate", null), 200);
        ok(get(student.session(), "/user_info"), 401);
        ok(post(null, "/login", Map.of("email", student.email(), "password", PASSWORD)), 403);

        ok(post(admin, "/users/" + student.id() + "/activate", null), 200);
        login(student.email(), PASSWORD);
    }

    @Test
    void adminCannotBeDeactivated() throws Exception {
        Cookie admin = adminSession();
        long adminId = get(admin, "/user_info").json().at("/user_info/id").asLong();
        ok(post(admin, "/users/" + adminId + "/deactivate", null), 403);
    }

    @Test
    void securityEventsAreAudited() throws Exception {
        Cookie admin = adminSession();
        Account student = newStudent();
        ok(post(null, "/login", Map.of("email", student.email(), "password", "wrong-password")), 401);

        JsonNode failures = ok(get(admin, "/audit/logs?action=LOGIN_FAILURE&size=5"), 200);
        assertThat(failures.get("total").asLong()).isPositive();
        JsonNode latest = failures.at("/logs/0");
        assertThat(latest.get("actor_email").asText()).isEqualTo(student.email());
        assertThat(latest.get("ip_address").asText()).isNotBlank();
    }

    @Test
    void malformedBodiesAreClientErrors() throws Exception {
        Cookie admin = adminSession();
        ok(post(admin, "/courses/create", Map.of("name", "No code")), 400);
        ok(post(admin, "/courses/create", null), 400);
        ok(post(admin, "/examinations/create", Map.of("course_id", "abc")), 400);
        ok(get(admin, "/courses/999999999"), 404);
    }
}
