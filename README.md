# Examination Management Portal

A web application for running examinations. Admins set up courses and examinations, examiners
publish time slots and grade students, and students book a slot and see their results.

This is a rewrite of [exam-management-app](https://github.com/23f2001665/exam-management-app)
(Flask + Angular) on a different stack:

| Part | Stack |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, Flyway |
| Database | PostgreSQL 17 |
| Cache, sessions, job queue | Redis 7 (Spring Cache, Spring Session) |
| Background jobs | Spring `@Scheduled` and a Redis-backed worker (the role Celery plays in the original) |
| Frontend | Vue 3 (`<script setup>`), Pinia, Vue Router, axios, Chart.js, Vite |
| Delivery | Docker Compose, GitHub Actions |

## What it does

**Admin** creates courses and examinations (with timelines and student instructions), assigns
or changes the examiner, defines rubrics, moves each examination through its lifecycle, adds and
edits examiners, searches students, examiners, examinations and bookings, views every slot and
booking, cancels or reschedules bookings, publishes results, reads the audit log and sees
charts of popular examinations, examiner workload and bookings per day.

**Examiner** creates slots (date, time, capacity, meeting link) during the slot creation period,
edits or deletes them until booking opens, scores each booked student against every rubric
criterion with remarks, and marks a closed examination as completed.

**Student** registers, searches and filters open examinations, books one slot per examination
during the booking window, can cancel until the booking deadline and book again, sees published
results with the examiner's feedback and rubric breakdown, downloads a scorecard, and exports
their examination history as CSV in the background (with an alert when it is ready).

**Emails**: a daily reminder (08:00 by default) to students with an examination the next day,
including the examiner, meeting link and instructions; an HTML monthly report to the admin on
the first of each month; and each student's result when results are published.

The frontend is responsive and can be installed as a desktop or home-screen app ("Install app"
in the sidebar, in browsers that support it).

An examination moves forward one step at a time:

```
draft -> slot_creation -> booking_open -> closed -> completed -> (results published)
```

## Run it

### Option 1: Docker Compose

Requires Docker with the Compose plugin.

```sh
docker compose up --build
```

Open <http://localhost:5173>. The API is on <http://localhost:8080>. Copy `.env.example` to
`.env` to change the admin account, database password, time zone or mail settings.

### Option 2: Local development, no Docker and no installed database

Requires JDK 21, Node.js 22.18+ (or 24.12+) and pnpm.

```sh
# Terminal 1: backend on http://localhost:8080
cd backend
./mvnw spring-boot:test-run -Dspring-boot.run.profiles=seed

# Terminal 2: frontend on http://localhost:5173
cd frontend
pnpm install
pnpm dev
```

`spring-boot:test-run` starts the application against an embedded PostgreSQL and an embedded
Redis, both downloaded as Maven test dependencies. Database data is kept in
`backend/target/dev-postgres` until `./mvnw clean`; Redis starts empty each time, which only
logs everyone out and empties the cache.

To use your own PostgreSQL and Redis instead, run `./mvnw spring-boot:run` with `DB_URL`,
`DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST` and `REDIS_PORT` set (defaults:
`jdbc:postgresql://localhost:5432/exam_portal`, `exam`, `exam`, `localhost`, `6379`).

### Demo accounts

The admin account is created on first start. The others exist when the `seed` profile is active
(it is in both options above); seeding only happens on an empty database.

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@exam.local` | `Admin@123` |
| Examiner | `asha.rao@exam.local`, `vikram.shah@exam.local` | `Examiner@123` |
| Student | `student1@exam.local` … `student6@exam.local` | `Student@123` |

The seed data contains one examination in each lifecycle status.

## Tests

```sh
cd backend
./mvnw test
```

The tests drive the real HTTP API, security filters and Redis-backed sessions included, against
a real PostgreSQL and Redis (the same embedded servers as above, so no Docker is needed). They
cover:

- authentication, role checks and immediate lock-out of a deactivated user;
- the whole lifecycle from draft to published results, including cancel, re-book, reschedule,
  per-criterion rubric scoring, and results and remarks hidden from students until published;
- booking only inside the booking window, and students unable to cancel after the deadline;
- the assigned examiner marking a closed examination as completed, and nothing else;
- searching users, examinations and bookings, the student dashboard and the chart data;
- twelve students booking a three-seat slot at the same instant: exactly three succeed;
- one student booking two slots of the same examination at once: exactly one booking results;
- the content of the reminder and monthly report emails.

## Configuration

All settings are environment variables with defaults in
[`backend/src/main/resources/application.yml`](backend/src/main/resources/application.yml).

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local `exam_portal` database | PostgreSQL connection |
| `REDIS_HOST`, `REDIS_PORT` | `localhost`, `6379` | Redis for the cache, sessions and export queue |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | `admin@exam.local`, `Admin@123` | First admin, created when none exists |
| `APP_TIMEZONE` | `Asia/Kolkata` | Zone for all wall-clock times and scheduled jobs |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Origins allowed to call the API with cookies |
| `SESSION_COOKIE_SECURE` | `false` | Set to `true` when served over HTTPS |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | empty host | SMTP; with no host, emails are skipped and logged |
| `DAILY_REMINDER_CRON` | `0 0 8 * * *` | When the daily reminder is sent (Spring cron, in `APP_TIMEZONE`) |
| `MONTHLY_REPORT_CRON` | `0 0 6 1 * *` | When the monthly report is sent |
| `SERVER_PORT` | `8080` | API port |

The frontend reads the API URL from `VITE_API_URL` at build time (see `frontend/.env.example`).

## API

Requests and responses are JSON with `snake_case` fields. Errors are `{"error": "..."}`.
Authentication is a session cookie (`exam_session`) set by `POST /login`.

| Area | Endpoints |
| --- | --- |
| Auth | `POST /login`, `POST /logout`, `POST /register`, `GET\|PATCH /user_info` |
| Users (admin) | `GET /users/all?q=&role=`, `GET\|PATCH /users/{id}`, `POST /users/{id}/activate\|deactivate`, `POST /users/create_examiner` |
| Courses | `GET /courses/all`, `GET /courses/{id}`, admin: `POST /courses/create`, `PATCH\|DELETE /courses/{id}` |
| Examinations | `GET /examinations/all?q=&status=&type=&course_id=`, `GET /examinations/{id}`, admin: `POST /examinations/create`, `PATCH\|DELETE /examinations/{id}`, admin and assigned examiner (closed to completed only): `PATCH /examinations/{id}/status`, `PATCH /examinations/{id}/assign_examiner`, `POST /examinations/{id}/publish_results` |
| Rubrics | admin: `POST /rubrics/create`, `PATCH\|DELETE /rubrics/{id}`; admin and assigned examiner: `GET /rubrics/examination/{id}`, `GET /rubrics/{id}` |
| Slots | examiner: `POST /slots/create`, `PATCH\|DELETE /slots/{id}`; `GET /slots/all`, `GET /slots/examination/{id}`, `GET /slots/examination/{id}/booked_students` |
| Bookings | student: `POST /bookings/create`; `PATCH /bookings/{id}` (cancel), admin: `POST /bookings/{id}/reschedule`; `GET /bookings/all`, `GET /bookings/{id}`, `GET /bookings/examination/{id}`, admin: `GET /bookings/search?q=&status=` |
| Evaluations | examiner: `POST /evaluations/create` (`scores` per rubric, or `total_marks` without rubrics), `GET /evaluations/pending`; student: `GET /evaluations/mine` (published only); `GET /evaluations/all`, `GET /evaluations/examination/{id}` |
| Summary | `GET /summary/users\|examinations\|bookings\|dashboard\|charts`, student: `GET /summary/student`, `GET /summary/export`, `GET /summary/export/{task_id}` |
| Audit (admin) | `GET /audit/logs?page=&size=&action=` |

Date-times are sent as `YYYY-MM-DD HH:MM`, dates as `YYYY-MM-DD` and times as `HH:MM`.

## Project layout

```
backend/
  src/main/java/com/examportal/
    user/ course/ examination/ rubric/ slot/ booking/ evaluation/   one package per feature:
                                                                    entity, repository, service, controller
    summary/          dashboard counts and the background CSV export
    notification/     scheduled reminder and report emails
    audit/            audit log
    security/ config/ common/
  src/main/resources/db/migration/   Flyway SQL migrations (the schema lives here, not in Hibernate)
  src/test/                          integration tests and the embedded PostgreSQL + Redis dev runner
frontend/
  src/views/{auth,admin,examiner,student}/   one file per screen
  src/components/  src/stores/  src/services/  src/router/
```

## Design decisions and trade-offs

**Session cookie instead of JWT.** The original used server-side sessions and the app is a
single first-party frontend, so a cookie is the simpler fit: logout and deactivation take
effect immediately, with nothing to revoke. Sessions are stored in Redis, so any number of
backend instances can serve the same user.

**CSRF protection is off.** The cookie is `SameSite=Lax` and every state-changing endpoint only
accepts JSON, which a cross-site page cannot send without a CORS preflight that the allow-list
rejects. If the API were ever served to browsers from a different site than the frontend, or
accepted form posts, CSRF tokens should be turned on.

**Seat counts are protected by row locks.** Booking, cancelling and rescheduling lock the
booking and slot rows (`SELECT ... FOR UPDATE`), always in the same order, so concurrent
requests queue instead of overbooking or deadlocking. The database also enforces one booking
per student per examination and `0 <= available_seats <= max_capacity` as constraints, so a
bug in the application code cannot corrupt the counts.

**Entities reference each other by id, not by JPA associations.** That keeps every query
explicit and avoids lazy-loading surprises, at the cost of a few hand-written joins.

**Reporting uses plain SQL.** Dashboard counts, the CSV export and the email reports are
aggregate queries, written directly with `JdbcClient` rather than through the ORM.

**Background jobs use Spring and Redis instead of Celery.** A CSV export request stores a task
in Redis and pushes its id onto a Redis list; a worker thread pops it, builds the CSV and stores
the result for ten minutes, and the student's browser polls until it is ready. The emails run on
Spring's scheduler, and each run first claims a Redis key, so with several backend instances
only one of them sends.

**Redis caching with expiry.** Courses, examinations, slot schedules and rubrics are read
through a Redis cache. Every write evicts the affected entries after its transaction commits,
and every entry also expires (five minutes; slot lists, whose seat counts change with each
booking, after one minute), so a missed eviction cannot serve stale data for long.

**One time zone.** Booking windows and slot times are wall-clock values with no zone, as in the
original. The whole application runs in `APP_TIMEZONE`, and the frontend shows the values as
they are.

**Audit log.** Logins (including failures), logouts and every state-changing action are
written to `audit_logs` with the actor, target and client address, in the same transaction as
the change they describe. Failed logins are stored even though the request fails.

### Behaviour that differs from the original

- Text input is trimmed and only emails are lower-cased. The original lower-cased every string,
  which altered names, remarks and meeting links.
- A student who cancels can book the same examination again; the cancelled booking is reused.
- The CSV export shows marks only after results are published, and shows the examiner's name
  instead of an id.
- Reassigning an examiner moves the examination's slots and pending evaluations to the new
  examiner.
- Marks above the examination's maximum are rejected, and so are timeline edits that would put
  booking before slot creation.
- A deactivated user is logged out on their next request.
- Mail is optional: the backend starts without SMTP settings.
- Examiners can read courses, and `booked_students` includes students who were already
  evaluated, so the examiner screens can show names.

## Known limitations

- No password reset or change-password screen.
- No login rate limiting.
- The frontend has no automated tests.
- Monthly reports are HTML emails, not PDFs, and reminders go by email only (no SMS or chat).
- The UI uses its own stylesheet rather than Bootstrap.
- The frontend only shows the booking and cancel buttons inside the booking window as seen by
  the browser's clock; the server enforces the windows in `APP_TIMEZONE` either way.
