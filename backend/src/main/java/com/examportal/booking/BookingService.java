package com.examportal.booking;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.common.Caches;
import com.examportal.evaluation.Evaluation;
import com.examportal.evaluation.EvaluationRepository;
import com.examportal.evaluation.EvaluationStatus;
import com.examportal.examination.Examination;
import com.examportal.examination.ExaminationRepository;
import com.examportal.examination.ExaminationService;
import com.examportal.examination.ExaminationStatus;
import com.examportal.security.AuthUser;
import com.examportal.slot.Slot;
import com.examportal.slot.SlotRepository;
import com.examportal.slot.SlotStatus;

/**
 * Seat accounting is protected by row locks. Every method that changes a seat count locks the
 * booking first (when one exists) and then the slot(s) in ascending id order, so two requests can
 * never wait on each other in a cycle.
 */
@Service
public class BookingService {

    private static final String ENTITY = "booking";

    private final BookingRepository bookings;
    private final SlotRepository slots;
    private final ExaminationRepository examinations;
    private final ExaminationService examinationService;
    private final EvaluationRepository evaluations;
    private final AuditService audit;
    private final Clock clock;
    private final Caches caches;

    public BookingService(BookingRepository bookings, SlotRepository slots, ExaminationRepository examinations,
            ExaminationService examinationService, EvaluationRepository evaluations, AuditService audit,
            Clock clock, Caches caches) {
        this.bookings = bookings;
        this.slots = slots;
        this.examinations = examinations;
        this.examinationService = examinationService;
        this.evaluations = evaluations;
        this.audit = audit;
        this.clock = clock;
        this.caches = caches;
    }

    /**
     * Books a seat. A student holds at most one booking per examination; booking again after a
     * cancellation reactivates that same booking instead of creating a second one.
     */
    @Transactional
    public Booking create(AuthUser student, Long slotId) {
        if (slotId == null || slotId <= 0) {
            throw ApiException.badRequest("Invalid slot ID");
        }
        Long examinationId = slots.findExaminationIdById(slotId)
                .orElseThrow(() -> ApiException.notFound("Examination slot not found"));
        Booking previous = bookings.findIdByExaminationAndStudent(examinationId, student.id())
                .flatMap(bookings::findByIdForUpdate)
                .orElse(null);
        Slot slot = slots.findByIdForUpdate(slotId)
                .orElseThrow(() -> ApiException.notFound("Examination slot not found"));
        Examination exam = examinations.findById(examinationId)
                .orElseThrow(() -> ApiException.notFound("Examination not found"));

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        if (exam.getStatus() != ExaminationStatus.BOOKING_OPEN) {
            throw ApiException.badRequest("Examinations are not open for booking");
        }
        if (now.isBefore(exam.getSlotBookingStart()) || now.isAfter(exam.getSlotBookingEnd())) {
            throw ApiException.badRequest("Slot booking period is not open");
        }
        if (previous != null && previous.getStatus() != BookingStatus.CANCELLED) {
            throw ApiException.badRequest("You have already booked this examination");
        }
        if (slot.getStatus() == SlotStatus.FULL || slot.getAvailableSeats() <= 0) {
            throw ApiException.badRequest("Examination slot is full");
        }
        if (slot.getStatus() != SlotStatus.AVAILABLE) {
            throw ApiException.badRequest("Examination slot is not available");
        }

        slot.takeSeat();
        Booking booking;
        if (previous == null) {
            // Two first-time requests from one student can both reach this point; the unique
            // constraint on (examination, student) rejects the second.
            booking = bookings.saveAndFlush(new Booking(examinationId, slot.getId(), student.id(), now));
        } else {
            booking = previous;
            booking.rebook(slot.getId(), now);
        }
        // The pending evaluation is what puts this booking on the examiner's to-do list.
        Evaluation evaluation = evaluations.findByBookingId(booking.getId()).orElse(null);
        if (evaluation == null) {
            evaluations.save(new Evaluation(booking.getId(), student.id(), slot.getExaminerId()));
        } else {
            evaluation.setExaminerId(slot.getExaminerId());
        }
        caches.evict(Caches.SLOTS, examinationId);
        audit.record(student, AuditAction.BOOKING_CREATED, ENTITY, booking.getId(), "slot " + slot.getId());
        return booking;
    }

    /**
     * The only supported status change is cancellation. A student can cancel their own booking
     * until the booking deadline; an admin can cancel any active booking at any time.
     */
    @Transactional
    public Booking changeStatus(AuthUser user, Long id, String requestedStatus) {
        Booking booking = bookings.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (user.isStudent() && !user.id().equals(booking.getStudentId())) {
            throw ApiException.forbidden("Unauthorized access");
        }
        if (requestedStatus == null) {
            return booking;
        }
        if (!BookingStatus.CANCELLED.value().equals(requestedStatus.trim().toLowerCase())) {
            throw ApiException.badRequest("Invalid status update");
        }
        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw ApiException.badRequest("Booking is not active");
        }
        if (user.isStudent()) {
            Examination exam = examinations.findById(booking.getExaminationId())
                    .orElseThrow(() -> ApiException.notFound("Examination not found"));
            if (exam.getStatus() != ExaminationStatus.BOOKING_OPEN
                    || LocalDateTime.now(clock).isAfter(exam.getSlotBookingEnd())) {
                throw ApiException.badRequest("Bookings can no longer be cancelled after the booking deadline");
            }
        }

        booking.setStatus(BookingStatus.CANCELLED);
        caches.evict(Caches.SLOTS, booking.getExaminationId());
        slots.findByIdForUpdate(booking.getSlotId()).ifPresent(Slot::releaseSeat);
        audit.record(user, AuditAction.BOOKING_CANCELLED, ENTITY, id, "slot " + booking.getSlotId());
        return booking;
    }

    @Transactional
    public Booking reschedule(AuthUser admin, Long id, Long newSlotId) {
        Booking booking = bookings.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (newSlotId == null || newSlotId <= 0) {
            throw ApiException.badRequest("Invalid slot ID");
        }
        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw ApiException.badRequest("Booking is not active");
        }
        Long oldSlotId = booking.getSlotId();
        if (newSlotId.equals(oldSlotId)) {
            throw ApiException.badRequest("Booking is already in this examination slot");
        }

        Slot first = slots.findByIdForUpdate(Math.min(oldSlotId, newSlotId)).orElse(null);
        Slot second = slots.findByIdForUpdate(Math.max(oldSlotId, newSlotId)).orElse(null);
        Slot newSlot = newSlotId < oldSlotId ? first : second;
        Slot oldSlot = newSlotId < oldSlotId ? second : first;
        if (newSlot == null) {
            throw ApiException.notFound("Examination slot not found");
        }
        if (!newSlot.getExaminationId().equals(booking.getExaminationId())) {
            throw ApiException.badRequest("Booking can only be rescheduled within the same examination");
        }
        if (newSlot.getStatus() != SlotStatus.AVAILABLE) {
            throw ApiException.badRequest("New examination slot is not available");
        }

        if (oldSlot != null) {
            oldSlot.releaseSeat();
        }
        newSlot.takeSeat();
        booking.setSlotId(newSlot.getId());
        caches.evict(Caches.SLOTS, booking.getExaminationId());
        evaluations.findByBookingId(id)
                .filter(evaluation -> evaluation.getStatus() == EvaluationStatus.PENDING)
                .ifPresent(evaluation -> evaluation.setExaminerId(newSlot.getExaminerId()));
        audit.record(admin, AuditAction.BOOKING_RESCHEDULED, ENTITY, id,
                "slot " + oldSlotId + " -> " + newSlot.getId());
        return booking;
    }

    /** Admins see all bookings, examiners the active bookings of their slots, students their own. */
    @Transactional(readOnly = true)
    public List<Booking> findVisibleTo(AuthUser user) {
        return switch (user.role()) {
            case ADMIN -> bookings.findAllByOrderByIdAsc();
            case EXAMINER -> bookings.findByExaminerAndStatus(user.id(), BookingStatus.BOOKED);
            case STUDENT -> bookings.findByStudentIdOrderByIdAsc(user.id());
        };
    }

    @Transactional(readOnly = true)
    public Booking getVisibleTo(AuthUser user, Long id) {
        Booking booking = bookings.findById(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        boolean allowed = switch (user.role()) {
            case ADMIN -> true;
            case EXAMINER -> slots.findById(booking.getSlotId())
                    .map(slot -> user.id().equals(slot.getExaminerId()))
                    .orElse(false);
            case STUDENT -> user.id().equals(booking.getStudentId());
        };
        if (!allowed) {
            throw ApiException.forbidden("Unauthorized access");
        }
        return booking;
    }

    @Transactional(readOnly = true)
    public List<Booking> findForExamination(AuthUser user, Long examinationId) {
        examinationService.requireManagedBy(user, examinationId);
        return bookings.findByExaminationIdOrderByIdAsc(examinationId);
    }
}
