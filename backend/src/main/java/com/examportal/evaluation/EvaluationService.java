package com.examportal.evaluation;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.booking.Booking;
import com.examportal.booking.BookingRepository;
import com.examportal.booking.BookingStatus;
import com.examportal.common.ApiException;
import com.examportal.common.Inputs;
import com.examportal.examination.Examination;
import com.examportal.examination.ExaminationRepository;
import com.examportal.examination.ExaminationService;
import com.examportal.rubric.Rubric;
import com.examportal.rubric.RubricRepository;
import com.examportal.security.AuthUser;
import com.examportal.slot.Slot;
import com.examportal.slot.SlotRepository;

@Service
public class EvaluationService {

    private final EvaluationRepository evaluations;
    private final EvaluationScoreRepository scores;
    private final RubricRepository rubrics;
    private final BookingRepository bookings;
    private final SlotRepository slots;
    private final ExaminationRepository examinations;
    private final ExaminationService examinationService;
    private final AuditService audit;
    private final Clock clock;

    public EvaluationService(EvaluationRepository evaluations, EvaluationScoreRepository scores,
            RubricRepository rubrics, BookingRepository bookings, SlotRepository slots,
            ExaminationRepository examinations, ExaminationService examinationService, AuditService audit,
            Clock clock) {
        this.evaluations = evaluations;
        this.scores = scores;
        this.rubrics = rubrics;
        this.bookings = bookings;
        this.slots = slots;
        this.examinations = examinations;
        this.examinationService = examinationService;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Records the marks for a booking and completes it. Each booking can be evaluated once. If
     * the examination has rubrics the examiner scores every criterion and the total is their sum.
     */
    @Transactional
    public EvaluationView submit(AuthUser examiner, EvaluationRequest request) {
        if (request.bookingId() == null || request.bookingId() <= 0) {
            throw ApiException.badRequest("Invalid booking ID");
        }
        Booking booking = bookings.findByIdForUpdate(request.bookingId())
                .orElseThrow(() -> ApiException.notFound("Booking not found"));
        Slot slot = slots.findById(booking.getSlotId()).orElse(null);
        if (slot == null || !examiner.id().equals(slot.getExaminerId())) {
            throw ApiException.forbidden("Forbidden");
        }

        Evaluation evaluation = evaluations.findByBookingId(booking.getId()).orElse(null);
        if (evaluation != null && evaluation.getStatus() == EvaluationStatus.SUBMITTED) {
            throw ApiException.badRequest("Evaluation already submitted for this booking");
        }
        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw ApiException.badRequest("Booking is not active");
        }

        Examination exam = examinations.findById(booking.getExaminationId())
                .orElseThrow(() -> ApiException.notFound("Examination not found"));
        Map<Long, BigDecimal> rubricMarks = rubricMarks(exam.getId(), request.scores());
        BigDecimal marks;
        if (rubricMarks.isEmpty()) {
            marks = request.totalMarks() == null ? BigDecimal.ZERO : request.totalMarks();
        } else {
            marks = rubricMarks.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        if (marks.signum() < 0) {
            throw ApiException.badRequest("Total marks cannot be negative");
        }
        if (marks.compareTo(exam.getMaxMarks()) > 0) {
            throw ApiException.badRequest("Total marks cannot exceed the maximum marks of the examination ("
                    + exam.getMaxMarks().stripTrailingZeros().toPlainString() + ")");
        }

        if (evaluation == null) {
            evaluation = new Evaluation(booking.getId(), booking.getStudentId(), examiner.id());
        }
        evaluation.submit(examiner.id(), marks, Inputs.clean(request.remarks()),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        evaluations.save(evaluation);
        List<EvaluationScore> saved = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : rubricMarks.entrySet()) {
            saved.add(scores.save(new EvaluationScore(evaluation.getId(), entry.getKey(), entry.getValue())));
        }
        booking.setStatus(BookingStatus.COMPLETED);
        audit.record(examiner, AuditAction.EVALUATION_SUBMITTED, "evaluation", evaluation.getId(),
                "booking " + booking.getId());
        return EvaluationView.from(evaluation, saved);
    }

    /** Validates the per-criterion scores; empty when the examination has no rubrics. */
    private Map<Long, BigDecimal> rubricMarks(Long examinationId, List<EvaluationRequest.Score> submitted) {
        List<Rubric> examRubrics = rubrics.findByExaminationIdOrderByIdAsc(examinationId);
        if (examRubrics.isEmpty()) {
            return Map.of();
        }
        Map<Long, BigDecimal> given = new HashMap<>();
        for (EvaluationRequest.Score score : submitted == null ? List.<EvaluationRequest.Score>of() : submitted) {
            if (score == null || score.rubricId() == null || score.marks() == null) {
                throw ApiException.badRequest("Each score needs a rubric and marks");
            }
            if (given.put(score.rubricId(), score.marks()) != null) {
                throw ApiException.badRequest("A rubric criterion was scored more than once");
            }
        }
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (Rubric rubric : examRubrics) {
            BigDecimal marks = given.remove(rubric.getId());
            if (marks == null) {
                throw ApiException.badRequest("Marks are required for the criterion \"" + rubric.getCriterionName()
                        + "\"");
            }
            if (marks.signum() < 0 || marks.compareTo(rubric.getMaxMarks()) > 0) {
                throw ApiException.badRequest("Marks for \"" + rubric.getCriterionName() + "\" must be between 0 and "
                        + rubric.getMaxMarks().stripTrailingZeros().toPlainString());
            }
            result.put(rubric.getId(), marks);
        }
        if (!given.isEmpty()) {
            throw ApiException.badRequest("A score refers to a rubric that does not belong to this examination");
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> findPendingFor(AuthUser examiner) {
        return withScores(evaluations.findPendingForExaminer(examiner.id()));
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> findAll() {
        return withScores(evaluations.findAllByOrderByIdAsc());
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> findForExamination(AuthUser user, Long examinationId) {
        examinationService.requireManagedBy(user, examinationId);
        return withScores(evaluations.findByExaminationId(examinationId));
    }

    private List<EvaluationView> withScores(List<Evaluation> found) {
        Map<Long, List<EvaluationScore>> byEvaluation = scores
                .findByEvaluationIdInOrderByRubricIdAsc(found.stream().map(Evaluation::getId).toList()).stream()
                .collect(Collectors.groupingBy(EvaluationScore::getEvaluationId));
        return found.stream()
                .map(evaluation -> EvaluationView.from(evaluation,
                        byEvaluation.getOrDefault(evaluation.getId(), List.of())))
                .toList();
    }
}
