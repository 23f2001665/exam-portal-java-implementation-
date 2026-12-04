package com.examportal.rubric;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.common.Caches;
import com.examportal.common.Inputs;
import com.examportal.examination.ExaminationService;
import com.examportal.security.AuthUser;

@Service
public class RubricService {

    private static final String ENTITY = "rubric";

    private final RubricRepository rubrics;
    private final ExaminationService examinations;
    private final AuditService audit;
    private final Caches caches;

    public RubricService(RubricRepository rubrics, ExaminationService examinations, AuditService audit,
            Caches caches) {
        this.rubrics = rubrics;
        this.examinations = examinations;
        this.audit = audit;
        this.caches = caches;
    }

    @Transactional
    public Rubric create(AuthUser actor, RubricRequest request) {
        if (request.examinationId() == null || request.criterionName() == null || request.maxMarks() == null) {
            throw ApiException.badRequest("Missing required fields");
        }
        if (request.examinationId() <= 0) {
            throw ApiException.badRequest("Invalid examination ID");
        }
        examinations.requireManagedBy(actor, request.examinationId());
        String criterionName = Inputs.clean(request.criterionName());
        if (criterionName == null) {
            throw ApiException.badRequest("Criterion name is required");
        }
        BigDecimal weightage = request.weightage() == null ? BigDecimal.ZERO : request.weightage();

        Rubric rubric = rubrics.save(new Rubric(request.examinationId(), criterionName,
                requirePositive(request.maxMarks()), requireNonNegative(weightage),
                Inputs.clean(request.description())));
        caches.evict(Caches.RUBRICS, rubric.getExaminationId());
        audit.record(actor, AuditAction.RUBRIC_CREATED, ENTITY, rubric.getId(), criterionName);
        return rubric;
    }

    /** The rubrics of one examination, read through the cache. */
    public List<RubricView> findForExamination(AuthUser user, Long examinationId) {
        examinations.requireManagedBy(user, examinationId);
        return caches.get(Caches.RUBRICS, examinationId,
                () -> rubrics.findByExaminationIdOrderByIdAsc(examinationId).stream()
                        .map(RubricView::from)
                        .toList());
    }

    @Transactional(readOnly = true)
    public Rubric get(AuthUser user, Long id) {
        Rubric rubric = find(id);
        examinations.requireManagedBy(user, rubric.getExaminationId());
        return rubric;
    }

    @Transactional
    public void update(AuthUser actor, Long id, RubricRequest request) {
        Rubric rubric = find(id);
        String criterionName = Inputs.clean(request.criterionName());
        if (criterionName != null) {
            rubric.setCriterionName(criterionName);
        }
        if (request.maxMarks() != null) {
            rubric.setMaxMarks(requirePositive(request.maxMarks()));
        }
        if (request.weightage() != null) {
            rubric.setWeightage(requireNonNegative(request.weightage()));
        }
        if (request.description() != null) {
            rubric.setDescription(Inputs.clean(request.description()));
        }
        caches.evict(Caches.RUBRICS, rubric.getExaminationId());
        audit.record(actor, AuditAction.RUBRIC_UPDATED, ENTITY, id, rubric.getCriterionName());
    }

    @Transactional
    public void delete(AuthUser actor, Long id) {
        Rubric rubric = find(id);
        rubrics.delete(rubric);
        caches.evict(Caches.RUBRICS, rubric.getExaminationId());
        audit.record(actor, AuditAction.RUBRIC_DELETED, ENTITY, id, rubric.getCriterionName());
    }

    private Rubric find(Long id) {
        return rubrics.findById(id).orElseThrow(() -> ApiException.notFound("Examination rubric not found"));
    }

    private static BigDecimal requirePositive(BigDecimal marks) {
        if (marks.signum() <= 0) {
            throw ApiException.badRequest("Maximum marks must be greater than 0");
        }
        return marks;
    }

    private static BigDecimal requireNonNegative(BigDecimal weightage) {
        if (weightage.signum() < 0) {
            throw ApiException.badRequest("Weightage cannot be negative");
        }
        return weightage;
    }
}
