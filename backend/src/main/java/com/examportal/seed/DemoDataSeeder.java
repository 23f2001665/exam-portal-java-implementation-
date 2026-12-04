package com.examportal.seed;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.booking.Booking;
import com.examportal.booking.BookingRepository;
import com.examportal.booking.BookingStatus;
import com.examportal.course.Course;
import com.examportal.course.CourseRepository;
import com.examportal.course.CourseStatus;
import com.examportal.evaluation.Evaluation;
import com.examportal.evaluation.EvaluationRepository;
import com.examportal.examination.Examination;
import com.examportal.examination.ExaminationRepository;
import com.examportal.examination.ExaminationStatus;
import com.examportal.examination.ExaminationType;
import com.examportal.rubric.Rubric;
import com.examportal.rubric.RubricRepository;
import com.examportal.slot.Slot;
import com.examportal.slot.SlotRepository;
import com.examportal.slot.SlotStatus;
import com.examportal.user.User;
import com.examportal.user.UserRepository;
import com.examportal.user.UserRole;

/**
 * Fills an empty database with demo data covering every examination status. Runs only with the
 * {@code seed} profile and does nothing if any course already exists.
 */
@Component
@Profile("seed")
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

    public static final String EXAMINER_PASSWORD = "Examiner@123";
    public static final String STUDENT_PASSWORD = "Student@123";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository users;
    private final CourseRepository courses;
    private final ExaminationRepository examinations;
    private final RubricRepository rubrics;
    private final SlotRepository slots;
    private final BookingRepository bookings;
    private final EvaluationRepository evaluations;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DemoDataSeeder(UserRepository users, CourseRepository courses, ExaminationRepository examinations,
            RubricRepository rubrics, SlotRepository slots, BookingRepository bookings,
            EvaluationRepository evaluations, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.courses = courses;
        this.examinations = examinations;
        this.rubrics = rubrics;
        this.slots = slots;
        this.bookings = bookings;
        this.evaluations = evaluations;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (courses.count() > 0) {
            log.info("Demo data not seeded: the database already has courses");
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        LocalDate today = now.toLocalDate();

        User asha = examiner("asha.rao@exam.local", "Asha", "Rao", "Computer Science");
        User vikram = examiner("vikram.shah@exam.local", "Vikram", "Shah", "Information Systems");

        String[][] names = {{"Meera", "Nair"}, {"Arjun", "Mehta"}, {"Priya", "Iyer"}, {"Rahul", "Verma"},
                {"Sneha", "Kapoor"}, {"Karan", "Joshi"}};
        List<User> students = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            students.add(users.save(new User("student" + (i + 1) + "@exam.local",
                    passwordEncoder.encode(STUDENT_PASSWORD), names[i][0], names[i][1], UserRole.STUDENT)));
        }

        Course python = courses.save(new Course("CS101", "Programming in Python",
                "Fundamentals of programming using Python.", CourseStatus.ACTIVE));
        Course dbms = courses.save(new Course("CS201", "Database Systems",
                "Relational modelling, SQL and transactions.", CourseStatus.ACTIVE));
        Course se = courses.save(new Course("CS301", "Software Engineering",
                "Requirements, design, testing and delivery.", CourseStatus.ACTIVE));

        // Draft: nothing has happened yet.
        exam(python, "Python Viva", ExaminationType.VIVA, 20, 50, asha, ExaminationStatus.DRAFT,
                now.plusDays(3), now.plusDays(10), now.plusDays(11), now.plusDays(20));

        // Slot creation: the examiner can add slots right now.
        Examination practical = exam(dbms, "DBMS Practical", ExaminationType.PRACTICAL, 90, 100, asha,
                ExaminationStatus.SLOT_CREATION, now.minusDays(1), now.plusDays(7), now.plusDays(8),
                now.plusDays(20));
        slot(practical, today.plusDays(22), LocalTime.of(10, 0), LocalTime.of(11, 30), 10, SlotStatus.AVAILABLE);
        rubric(practical, "Schema design", 40, 40);
        rubric(practical, "Query correctness", 60, 60);

        // Booking open: students can book; some already have.
        Examination demo = exam(se, "Project Demo", ExaminationType.PROJECT_DEMO, 30, 100, vikram,
                ExaminationStatus.BOOKING_OPEN, now.minusDays(10), now.minusDays(3), now.minusDays(2),
                now.plusDays(10));
        Slot demoTomorrow = slot(demo, today.plusDays(1), LocalTime.of(9, 0), LocalTime.of(9, 30), 2,
                SlotStatus.AVAILABLE);
        Slot demoLater = slot(demo, today.plusDays(3), LocalTime.of(14, 0), LocalTime.of(14, 30), 3,
                SlotStatus.AVAILABLE);
        slot(demo, today.plusDays(5), LocalTime.of(11, 0), LocalTime.of(11, 30), 1, SlotStatus.AVAILABLE);
        demo.setInstructions("Join the meeting link five minutes early with your project running locally.\n"
                + "Share your screen and keep the repository open for questions.");
        rubric(demo, "Working software", 50, 50);
        rubric(demo, "Code quality", 30, 30);
        rubric(demo, "Presentation", 20, 20);
        book(demoTomorrow, students.get(0), now.minusDays(1), null);
        book(demoTomorrow, students.get(1), now.minusDays(1), null);
        book(demoLater, students.get(2), now.minusHours(5), null);

        // Closed: booking is over and the examiner still has evaluations to submit.
        Examination viva = exam(dbms, "DBMS Viva", ExaminationType.VIVA, 15, 25, asha, ExaminationStatus.CLOSED,
                now.minusDays(20), now.minusDays(12), now.minusDays(11), now.minusDays(2));
        Slot vivaSlot = slot(viva, today.minusDays(1), LocalTime.of(15, 0), LocalTime.of(17, 0), 5,
                SlotStatus.AVAILABLE);
        book(vivaSlot, students.get(3), now.minusDays(6), null);
        book(vivaSlot, students.get(4), now.minusDays(5), null);

        // Completed with published results.
        Examination midterm = exam(python, "Python Mid-term Assessment", ExaminationType.ASSESSMENT, 60, 100,
                vikram, ExaminationStatus.COMPLETED, now.minusDays(40), now.minusDays(30), now.minusDays(29),
                now.minusDays(15));
        midterm.setResultsPublished(true);
        Slot midtermSlot = slot(midterm, today.minusDays(10), LocalTime.of(10, 0), LocalTime.of(11, 0), 6,
                SlotStatus.AVAILABLE);
        int[] marks = {82, 67, 91, 74};
        for (int i = 0; i < marks.length; i++) {
            book(midtermSlot, students.get(i), now.minusDays(20), BigDecimal.valueOf(marks[i]));
        }
        midtermSlot.setStatus(SlotStatus.COMPLETED);

        log.info("Seeded demo data: examiners use password {}, students (student1..{}@exam.local) use {}",
                EXAMINER_PASSWORD, names.length, STUDENT_PASSWORD);
    }

    private User examiner(String email, String firstName, String lastName, String department) {
        User user = new User(email, passwordEncoder.encode(EXAMINER_PASSWORD), firstName, lastName,
                UserRole.EXAMINER);
        user.setDepartment(department);
        return users.save(user);
    }

    private Examination exam(Course course, String name, ExaminationType type, int duration, int maxMarks,
            User examiner, ExaminationStatus status, LocalDateTime creationStart, LocalDateTime creationEnd,
            LocalDateTime bookingStart, LocalDateTime bookingEnd) {
        Examination exam = new Examination();
        exam.setCourseId(course.getId());
        exam.setName(name);
        exam.setType(type);
        exam.setDuration(duration);
        exam.setMaxMarks(BigDecimal.valueOf(maxMarks));
        exam.setExaminerId(examiner.getId());
        exam.setStatus(status);
        exam.setSlotCreationStart(creationStart);
        exam.setSlotCreationEnd(creationEnd);
        exam.setSlotBookingStart(bookingStart);
        exam.setSlotBookingEnd(bookingEnd);
        return examinations.save(exam);
    }

    private Slot slot(Examination exam, LocalDate date, LocalTime start, LocalTime end, int capacity,
            SlotStatus status) {
        Slot slot = new Slot(exam.getId(), exam.getExaminerId(), date, start, end, capacity,
                "https://meet.example.com/exam-" + exam.getId() + "-" + date);
        slot.setStatus(status);
        return slots.save(slot);
    }

    private void rubric(Examination exam, String criterion, int maxMarks, int weightage) {
        rubrics.save(new Rubric(exam.getId(), criterion, BigDecimal.valueOf(maxMarks),
                BigDecimal.valueOf(weightage), null));
    }

    /** Books a seat; with marks the booking is also evaluated and completed. */
    private void book(Slot slot, User student, LocalDateTime when, BigDecimal marks) {
        slot.takeSeat();
        Booking booking = bookings.save(new Booking(slot.getExaminationId(), slot.getId(), student.getId(), when));
        Evaluation evaluation = new Evaluation(booking.getId(), student.getId(), slot.getExaminerId());
        if (marks != null) {
            evaluation.submit(slot.getExaminerId(), marks, "Evaluated during the demo data setup.",
                    when.plusDays(10));
            booking.setStatus(BookingStatus.COMPLETED);
        }
        evaluations.save(evaluation);
    }
}
