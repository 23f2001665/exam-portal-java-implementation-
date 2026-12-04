package com.examportal.course;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.common.Caches;
import com.examportal.common.DbEnum;
import com.examportal.common.Inputs;
import com.examportal.security.AuthUser;

/** Courses change rarely and are read on most screens, so reads are cached and every write clears the cache. */
@Service
public class CourseService {

    private static final String ENTITY = "course";

    private final CourseRepository courses;
    private final AuditService audit;
    private final Caches caches;

    public CourseService(CourseRepository courses, AuditService audit, Caches caches) {
        this.courses = courses;
        this.audit = audit;
        this.caches = caches;
    }

    public List<CourseView> findAll() {
        return caches.get(Caches.COURSES, "all",
                () -> courses.findAllByOrderByIdAsc().stream().map(CourseView::from).toList());
    }

    public CourseView get(Long id) {
        return caches.get(Caches.COURSES, id, () -> CourseView.from(find(id)));
    }

    @Transactional
    public CourseView create(AuthUser actor, CourseRequest request) {
        if (request.code() == null || request.name() == null) {
            throw ApiException.badRequest("Missing required fields");
        }
        String code = normalizeCode(request.code());
        String name = Inputs.clean(request.name());
        if (code == null || name == null) {
            throw ApiException.badRequest("Course code and name are required");
        }
        if (courses.findByCode(code).isPresent()) {
            throw ApiException.conflict("Course with this code already exists");
        }
        CourseStatus status = DbEnum.parse(CourseStatus.class, request.status()).orElse(CourseStatus.ACTIVE);

        Course course = courses.save(new Course(code, name, Inputs.clean(request.description()), status));
        caches.clear(Caches.COURSES);
        audit.record(actor, AuditAction.COURSE_CREATED, ENTITY, course.getId(), code);
        return CourseView.from(course);
    }

    @Transactional
    public void update(AuthUser actor, Long id, CourseRequest request) {
        Course course = find(id);

        if (request.code() != null) {
            String code = normalizeCode(request.code());
            if (code == null) {
                throw ApiException.badRequest("Course code cannot be empty");
            }
            if (courses.findByCode(code).filter(other -> !other.getId().equals(id)).isPresent()) {
                throw ApiException.conflict("Course with this code already exists");
            }
            course.setCode(code);
        }
        if (request.name() != null) {
            String name = Inputs.clean(request.name());
            if (name == null) {
                throw ApiException.badRequest("Course name cannot be empty");
            }
            course.setName(name);
        }
        if (request.description() != null) {
            course.setDescription(Inputs.clean(request.description()));
        }
        if (request.status() != null) {
            course.setStatus(DbEnum.parse(CourseStatus.class, request.status())
                    .orElseThrow(() -> ApiException.badRequest("Invalid status value")));
        }
        caches.clear(Caches.COURSES);
        audit.record(actor, AuditAction.COURSE_UPDATED, ENTITY, id, course.getCode());
    }

    /** Deleting a course also deletes its examinations, slots, bookings and evaluations. */
    @Transactional
    public void delete(AuthUser actor, Long id) {
        Course course = find(id);
        courses.delete(course);
        caches.clear(Caches.COURSES, Caches.EXAMINATIONS, Caches.SLOTS, Caches.RUBRICS);
        audit.record(actor, AuditAction.COURSE_DELETED, ENTITY, id, course.getCode());
    }

    private Course find(Long id) {
        return courses.findById(id).orElseThrow(() -> ApiException.notFound("Course not found"));
    }

    private static String normalizeCode(String code) {
        String cleaned = Inputs.clean(code);
        return cleaned == null ? null : cleaned.toUpperCase();
    }
}
