package com.examportal.examination;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.common.Caches;
import com.examportal.common.DbEnum;
import com.examportal.common.Inputs;
import com.examportal.course.CourseRepository;
import com.examportal.evaluation.EvaluationRepository;
import com.examportal.notification.NotificationService;
import com.examportal.security.AuthUser;
import com.examportal.slot.SlotRepository;
import com.examportal.user.User;
import com.examportal.user.UserRepository;
import com.examportal.user.UserRole;

@Service
public class ExaminationService {

    private static final String ENTITY = "examination";

    /** The lifecycle only ever moves forward, one step at a time. */
    private static final Map<ExaminationStatus, ExaminationStatus> NEXT_STATUS = Map.of(
            ExaminationStatus.DRAFT, ExaminationStatus.SLOT_CREATION,
            ExaminationStatus.SLOT_CREATION, ExaminationStatus.BOOKING_OPEN,
            ExaminationStatus.BOOKING_OPEN, ExaminationStatus.CLOSED,
            ExaminationStatus.CLOSED, ExaminationStatus.COMPLETED);

    private final ExaminationRepository examinations;
    private final CourseRepository courses;
    private final UserRepository users;
    private final SlotRepository slots;
    private final EvaluationRepository evaluations;
    private final AuditService audit;
    private final Caches caches;
    private final NotificationService notifications;

    public ExaminationService(ExaminationRepository examinations, CourseRepository courses, UserRepository users,
            SlotRepository slots, EvaluationRepository evaluations, AuditService audit, Caches caches,
            NotificationService notifications) {
        this.examinations = examinations;
        this.courses = courses;
        this.users = users;
        this.slots = slots;
        this.evaluations = evaluations;
        this.audit = audit;
        this.caches = caches;
        this.notifications = notifications;
    }

    /** Optional filters for {@link #search}; blank values are ignored. */
    public record Filter(String query, String status, String type, Long courseId) {
    }

    /**
     * Admins see everything, examiners their assigned examinations, students those open for
     * booking. The filter narrows that set further.
     */
    @Transactional(readOnly = true)
    public List<Examination> search(AuthUser user, Filter filter) {
        Specification<Examination> spec = switch (user.role()) {
            case ADMIN -> Specification.allOf();
            case EXAMINER -> (root, q, cb) -> cb.equal(root.get("examinerId"), user.id());
            case STUDENT -> (root, q, cb) -> cb.equal(root.get("status"), ExaminationStatus.BOOKING_OPEN);
        };
        String text = Inputs.clean(filter.query());
        if (text != null) {
            String pattern = Inputs.likePattern(text);
            spec = spec.and((root, q, cb) -> cb.like(cb.lower(root.get("name")), pattern, '\\'));
        }
        if (Inputs.clean(filter.status()) != null) {
            ExaminationStatus status = DbEnum.parse(ExaminationStatus.class, filter.status())
                    .orElseThrow(() -> ApiException.badRequest("Invalid status value"));
            spec = spec.and((root, q, cb) -> cb.equal(root.get("status"), status));
        }
        if (Inputs.clean(filter.type()) != null) {
            ExaminationType type = parseType(filter.type());
            spec = spec.and((root, q, cb) -> cb.equal(root.get("type"), type));
        }
        if (filter.courseId() != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("courseId"), filter.courseId()));
        }
        return examinations.findAll(spec, Sort.by("id"));
    }

    /** Reads one examination through the cache; the access check is applied to the cached value. */
    public ExaminationView getVisibleTo(AuthUser user, Long id) {
        ExaminationView exam = caches.get(Caches.EXAMINATIONS, id, () -> ExaminationView.from(find(id)));
        if (user.isExaminer() && !user.id().equals(exam.examinerId())) {
            // Do not reveal that an examination assigned to someone else exists.
            throw ApiException.notFound("Examination not found");
        }
        return exam;
    }

    /** Loads an examination for an admin or its assigned examiner; anyone else is refused. */
    @Transactional(readOnly = true)
    public Examination requireManagedBy(AuthUser user, Long id) {
        Examination exam = find(id);
        if (user.isAdmin() || (user.isExaminer() && user.id().equals(exam.getExaminerId()))) {
            return exam;
        }
        throw ApiException.forbidden("Forbidden");
    }

    @Transactional
    public Examination create(AuthUser actor, ExaminationRequests.Save request) {
        if (request.courseId() == null || request.name() == null || request.duration() == null
                || request.maxMarks() == null || request.slotCreationStart() == null
                || request.slotCreationEnd() == null || request.slotBookingStart() == null
                || request.slotBookingEnd() == null) {
            throw ApiException.badRequest("Missing required fields");
        }
        if (request.courseId() <= 0) {
            throw ApiException.badRequest("Invalid course ID");
        }
        if (!courses.existsById(request.courseId())) {
            throw ApiException.notFound("Course not found");
        }
        String name = Inputs.clean(request.name());
        if (name == null) {
            throw ApiException.badRequest("Examination name is required");
        }

        Examination exam = new Examination();
        exam.setCourseId(request.courseId());
        exam.setName(name);
        exam.setType(request.type() == null || request.type().isBlank()
                ? ExaminationType.ASSESSMENT
                : parseType(request.type()));
        exam.setDuration(requirePositiveDuration(request.duration()));
        exam.setMaxMarks(requirePositiveMarks(request.maxMarks()));
        exam.setSlotCreationStart(Inputs.dateTime(request.slotCreationStart(), "slot_creation_start"));
        exam.setSlotCreationEnd(Inputs.dateTime(request.slotCreationEnd(), "slot_creation_end"));
        exam.setSlotBookingStart(Inputs.dateTime(request.slotBookingStart(), "slot_booking_start"));
        exam.setSlotBookingEnd(Inputs.dateTime(request.slotBookingEnd(), "slot_booking_end"));
        requireValidTimeline(exam);
        exam.setInstructions(Inputs.clean(request.instructions()));
        if (request.examinerId() != null) {
            if (findExaminer(request.examinerId()) == null) {
                throw ApiException.badRequest("Invalid examiner user");
            }
            exam.setExaminerId(request.examinerId());
        }

        examinations.save(exam);
        audit.record(actor, AuditAction.EXAMINATION_CREATED, ENTITY, exam.getId(), name);
        return exam;
    }

    @Transactional
    public void update(AuthUser actor, Long id, ExaminationRequests.Save request) {
        Examination exam = find(id);

        String name = Inputs.clean(request.name());
        if (name != null) {
            exam.setName(name);
        }
        if (request.type() != null && !request.type().isBlank()) {
            exam.setType(parseType(request.type()));
        }
        if (request.duration() != null) {
            exam.setDuration(requirePositiveDuration(request.duration()));
        }
        if (request.maxMarks() != null) {
            exam.setMaxMarks(requirePositiveMarks(request.maxMarks()));
        }
        LocalDateTime creationStart = Inputs.dateTime(request.slotCreationStart(), "slot_creation_start");
        LocalDateTime creationEnd = Inputs.dateTime(request.slotCreationEnd(), "slot_creation_end");
        LocalDateTime bookingStart = Inputs.dateTime(request.slotBookingStart(), "slot_booking_start");
        LocalDateTime bookingEnd = Inputs.dateTime(request.slotBookingEnd(), "slot_booking_end");
        if (creationStart != null) {
            exam.setSlotCreationStart(creationStart);
        }
        if (creationEnd != null) {
            exam.setSlotCreationEnd(creationEnd);
        }
        if (bookingStart != null) {
            exam.setSlotBookingStart(bookingStart);
        }
        if (bookingEnd != null) {
            exam.setSlotBookingEnd(bookingEnd);
        }
        requireValidTimeline(exam);
        // An empty string clears the instructions; an absent field leaves them alone.
        if (request.instructions() != null) {
            exam.setInstructions(Inputs.clean(request.instructions()));
        }

        caches.evict(Caches.EXAMINATIONS, id);
        audit.record(actor, AuditAction.EXAMINATION_UPDATED, ENTITY, id, exam.getName());
    }

    /** Deleting an examination also deletes its rubrics, slots, bookings and evaluations. */
    @Transactional
    public void delete(AuthUser actor, Long id) {
        Examination exam = find(id);
        examinations.delete(exam);
        caches.evict(Caches.EXAMINATIONS, id);
        caches.evict(Caches.SLOTS, id);
        caches.evict(Caches.RUBRICS, id);
        audit.record(actor, AuditAction.EXAMINATION_DELETED, ENTITY, id, exam.getName());
    }

    /**
     * Moves the examination to the next status. An admin may take every step; the assigned
     * examiner may only mark a closed examination as completed.
     *
     * @return {@code true} if the status changed, {@code false} if it was already the requested one
     */
    @Transactional
    public boolean changeStatus(AuthUser actor, Long id, String requested) {
        Examination exam = requireManagedBy(actor, id);
        ExaminationStatus target = DbEnum.parse(ExaminationStatus.class, requested)
                .orElseThrow(() -> ApiException.badRequest("Invalid status value"));
        ExaminationStatus current = exam.getStatus();
        if (target == current) {
            return false;
        }
        if (NEXT_STATUS.get(current) != target) {
            throw ApiException.badRequest("Invalid status transition");
        }
        if (actor.isExaminer() && target != ExaminationStatus.COMPLETED) {
            throw ApiException.forbidden("Examiners can only mark a closed examination as completed");
        }
        exam.setStatus(target);
        caches.evict(Caches.EXAMINATIONS, id);
        audit.record(actor, AuditAction.EXAMINATION_STATUS_CHANGED, ENTITY, id,
                current.value() + " -> " + target.value());
        return true;
    }

    /**
     * Reassigns the examination. Existing slots and not-yet-submitted evaluations move to the new
     * examiner so the previous one loses access; submitted evaluations keep their original author.
     */
    @Transactional
    public void assignExaminer(AuthUser actor, Long id, Long examinerId) {
        Examination exam = find(id);
        if (examinerId == null || examinerId <= 0) {
            throw ApiException.badRequest("Invalid examiner ID");
        }
        User examiner = findExaminer(examinerId);
        if (examiner == null) {
            throw ApiException.notFound("Examiner not found or not an examiner");
        }
        exam.setExaminerId(examinerId);
        slots.reassignExaminer(id, examinerId);
        evaluations.reassignPending(id, examinerId);
        caches.evict(Caches.EXAMINATIONS, id);
        caches.evict(Caches.SLOTS, id);
        audit.record(actor, AuditAction.EXAMINER_ASSIGNED, ENTITY, id, examiner.getEmail());
    }

    /**
     * Publishes the results and, once that is committed, emails each evaluated student.
     *
     * @return {@code true} if results were published now, {@code false} if they already were
     */
    @Transactional
    public boolean publishResults(AuthUser actor, Long id) {
        Examination exam = find(id);
        if (exam.getStatus() != ExaminationStatus.COMPLETED) {
            throw ApiException.badRequest("Examination must be completed before results can be published");
        }
        if (exam.isResultsPublished()) {
            return false;
        }
        exam.setResultsPublished(true);
        caches.evict(Caches.EXAMINATIONS, id);
        Caches.afterCommit(() -> notifications.sendResultsPublished(id));
        audit.record(actor, AuditAction.RESULTS_PUBLISHED, ENTITY, id, exam.getName());
        return true;
    }

    private Examination find(Long id) {
        return examinations.findById(id).orElseThrow(() -> ApiException.notFound("Examination not found"));
    }

    private User findExaminer(Long examinerId) {
        return users.findById(examinerId).filter(user -> user.getRole() == UserRole.EXAMINER).orElse(null);
    }

    private static ExaminationType parseType(String type) {
        return DbEnum.parse(ExaminationType.class, type)
                .orElseThrow(() -> ApiException.badRequest("Invalid examination type value"));
    }

    private static int requirePositiveDuration(Integer duration) {
        if (duration <= 0) {
            throw ApiException.badRequest("Duration must be greater than 0");
        }
        return duration;
    }

    private static BigDecimal requirePositiveMarks(BigDecimal marks) {
        if (marks.signum() <= 0) {
            throw ApiException.badRequest("Maximum marks must be greater than 0");
        }
        return marks;
    }

    private static void requireValidTimeline(Examination exam) {
        if (exam.getSlotCreationStart() == null || exam.getSlotCreationEnd() == null
                || !exam.getSlotCreationStart().isBefore(exam.getSlotCreationEnd())) {
            throw ApiException.badRequest("Slot creation start/end date time error");
        }
        if (exam.getSlotBookingStart() == null || exam.getSlotBookingEnd() == null
                || !exam.getSlotBookingStart().isBefore(exam.getSlotBookingEnd())) {
            throw ApiException.badRequest("Slot booking start/end date time error");
        }
        if (exam.getSlotCreationEnd().isAfter(exam.getSlotBookingStart())) {
            throw ApiException.badRequest("Slot booking start must be after slot creation end");
        }
    }
}
