package com.examportal.rubric;

import java.io.Serializable;
import java.math.BigDecimal;

public record RubricView(Long id, Long examinationId, String criterionName, BigDecimal maxMarks,
        BigDecimal weightage, String description)
        implements Serializable {

    public static RubricView from(Rubric rubric) {
        return new RubricView(rubric.getId(), rubric.getExaminationId(), rubric.getCriterionName(),
                rubric.getMaxMarks(), rubric.getWeightage(), rubric.getDescription());
    }
}
