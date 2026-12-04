package com.examportal.slot;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.booking.BookingRepository;
import com.examportal.common.ApiException;
import com.examportal.common.Caches;
import com.examportal.common.Inputs;
import com.examportal.examination.Examination;
import com.examportal.examination.ExaminationRepository;
import com.examportal.examination.ExaminationService;
import com.examportal.examination.ExaminationStatus;
import com.examportal.security.AuthUser;
import com.examportal.user.User;

@Service
public class SlotService {

    private static final String ENTITY = "slot";

    private final SlotRepository slots;
    private final ExaminationRepository examinations;
    private final ExaminationService examinationService;
    private final BookingRepository bookings;
    private final AuditService audit;
    private final Clock clock;
    private final Caches caches;

    public SlotService(SlotRepository slots, ExaminationRepository examinations,
            ExaminationService examinationService, BookingRepository bookings, AuditService audit, Clock clock,
            Caches caches) {
        this.slots = slots;
        this.examinations = examinations;
        this.examinationService = examinationService;
        this.bookings = bookings;
        this.audit = audit;
        this.clock = clock;
        this.caches = caches;
    }

    @Transactional
    public Slot create(AuthUser examiner, SlotRequest request) {
        if (request.examinationId() == null || request.examinationId() <= 0) {
            throw ApiException.badRequest("Invalid examination ID");
        }
        Examination exam = examinations.findById(request.examinationId())
                .orElseThrow(() -> ApiException.notFound("Examination not found"));
        if (!examiner.id().equals(exam.getExaminerId())) {
            throw ApiException.forbidden("Forbidden");
        }
        if (exam.getStatus() != ExaminationStatus.SLOT_CREATION) {
            throw ApiException.badRequest(
                    "Examinations slots can be created only during the slot creation period");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (now.isBefore(exam.getSlotCreationStart()) || now.isAfter(exam.getSlotCreationEnd())) {
            throw ApiException.badRequest("Slot creation period is not open");
        }

        LocalDate date = Inputs.date(request.date(), "date");
        if (date == null) {
            throw ApiException.badRequest("Examination date is required");
        }
        LocalTime startTime = Inputs.time(request.startTime(), "start_time");
        LocalTime endTime = Inputs.time(request.endTime(), "end_time");
        if (startTime == null || endTime == null) {
            throw ApiException.badRequest("Start time and end time are required");
        }
        requireValidWindow(startTime, endTime);
        int capacity = request.maxCapacity() == null ? 1 : requirePositiveCapacity(request.maxCapacity());

        Slot slot = slots.save(new Slot(exam.getId(), examiner.id(), date, startTime, endTime, capacity,
                Inputs.clean(request.meetingLink())));
        caches.evict(Caches.SLOTS, exam.getId());
        audit.record(examiner, AuditAction.SLOT_CREATED, ENTITY, slot.getId(), "examination " + exam.getId());
        return slot;
    }

    @Transactional(readOnly = true)
    public List<Slot> findVisibleTo(AuthUser user) {
        return user.isAdmin() ? slots.findAllByOrderByIdAsc() : slots.findByExaminerIdOrderByIdAsc(user.id());
    }

    /**
     * The schedule of one examination, read through the cache. Students may list the slots of any
     * examination: they need them to pick one to book.
     */
    public List<SlotView> findForExamination(AuthUser user, Long examinationId) {
        if (user.isStudent()) {
            if (!examinations.existsById(examinationId)) {
                throw ApiException.notFound("Examination not found");
            }
        } else {
            examinationService.requireManagedBy(user, examinationId);
        }
        return caches.get(Caches.SLOTS, examinationId,
                () -> slots.findByExaminationIdOrderByDateAscStartTimeAscIdAsc(examinationId).stream()
                        .map(SlotView::from)
                        .toList());
    }

    @Transactional(readOnly = true)
    public List<User> findBookedStudents(AuthUser user, Long examinationId) {
        examinationService.requireManagedBy(user, examinationId);
        return bookings.findBookedStudents(examinationId);
    }

    @Transactional
    public Slot update(AuthUser examiner, Long id, SlotRequest request) {
        Slot slot = findEditable(examiner, id, "updated");

        LocalDate date = Inputs.date(request.date(), "date");
        LocalTime startTime = Inputs.time(request.startTime(), "start_time");
        LocalTime endTime = Inputs.time(request.endTime(), "end_time");
        if (date != null) {
            slot.setDate(date);
        }
        if (startTime != null) {
            slot.setStartTime(startTime);
        }
        if (endTime != null) {
            slot.setEndTime(endTime);
        }
        requireValidWindow(slot.getStartTime(), slot.getEndTime());
        if (request.maxCapacity() != null) {
            // Editing is only possible before booking opens, so no seat is taken yet.
            slot.resetCapacity(requirePositiveCapacity(request.maxCapacity()));
        }
        if (request.meetingLink() != null) {
            slot.setMeetingLink(Inputs.clean(request.meetingLink()));
        }
        caches.evict(Caches.SLOTS, slot.getExaminationId());
        audit.record(examiner, AuditAction.SLOT_UPDATED, ENTITY, id, null);
        return slot;
    }

    @Transactional
    public void delete(AuthUser examiner, Long id) {
        Slot slot = findEditable(examiner, id, "deleted");
        slots.delete(slot);
        caches.evict(Caches.SLOTS, slot.getExaminationId());
        audit.record(examiner, AuditAction.SLOT_DELETED, ENTITY, id, "examination " + slot.getExaminationId());
    }

    private Slot findEditable(AuthUser examiner, Long id, String verb) {
        Slot slot = slots.findById(id).orElseThrow(() -> ApiException.notFound("Examination slot not found"));
        Examination exam = examinations.findById(slot.getExaminationId())
                .orElseThrow(() -> ApiException.notFound("Examination not found"));
        if (!examiner.id().equals(exam.getExaminerId())) {
            throw ApiException.forbidden("Forbidden");
        }
        if (exam.getStatus() != ExaminationStatus.DRAFT && exam.getStatus() != ExaminationStatus.SLOT_CREATION) {
            throw ApiException.badRequest(
                    "Examination slots cannot be " + verb + " after student booking begins");
        }
        return slot;
    }

    private static void requireValidWindow(LocalTime startTime, LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw ApiException.badRequest("End time must be after start time");
        }
    }

    private static int requirePositiveCapacity(Integer capacity) {
        if (capacity <= 0) {
            throw ApiException.badRequest("Maximum capacity must be greater than 0");
        }
        return capacity;
    }
}
