package com.examportal.rubric;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.examportal.common.BaseEntity;

@Entity
@Table(name = "examination_rubrics")
public class Rubric extends BaseEntity {

    @Column(name = "examination_id", nullable = false)
    private Long examinationId;

    @Column(name = "criterion_name", nullable = false)
    private String criterionName;

    @Column(name = "max_marks", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxMarks;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal weightage = BigDecimal.ZERO;

    @Column(columnDefinition = "text")
    private String description;

    protected Rubric() {
    }

    public Rubric(Long examinationId, String criterionName, BigDecimal maxMarks, BigDecimal weightage,
            String description) {
        this.examinationId = examinationId;
        this.criterionName = criterionName;
        this.maxMarks = maxMarks;
        this.weightage = weightage;
        this.description = description;
    }

    public Long getExaminationId() {
        return examinationId;
    }

    public String getCriterionName() {
        return criterionName;
    }

    public void setCriterionName(String criterionName) {
        this.criterionName = criterionName;
    }

    public BigDecimal getMaxMarks() {
        return maxMarks;
    }

    public void setMaxMarks(BigDecimal maxMarks) {
        this.maxMarks = maxMarks;
    }

    public BigDecimal getWeightage() {
        return weightage;
    }

    public void setWeightage(BigDecimal weightage) {
        this.weightage = weightage;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
