package com.examportal.examination;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.examportal.common.BaseEntity;

@Entity
@Table(name = "examinations")
public class Examination extends BaseEntity {

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private ExaminationType type = ExaminationType.ASSESSMENT;

    @Column(nullable = false)
    private int duration = 60;

    @Column(name = "max_marks", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "slot_creation_start", nullable = false)
    private LocalDateTime slotCreationStart;

    @Column(name = "slot_creation_end", nullable = false)
    private LocalDateTime slotCreationEnd;

    @Column(name = "slot_booking_start", nullable = false)
    private LocalDateTime slotBookingStart;

    @Column(name = "slot_booking_end", nullable = false)
    private LocalDateTime slotBookingEnd;

    @Column(nullable = false)
    private ExaminationStatus status = ExaminationStatus.DRAFT;

    @Column(name = "examiner_id")
    private Long examinerId;

    @Column(name = "results_published", nullable = false)
    private boolean resultsPublished;

    @Column(columnDefinition = "text")
    private String instructions;

    public Examination() {
    }

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ExaminationType getType() {
        return type;
    }

    public void setType(ExaminationType type) {
        this.type = type;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public BigDecimal getMaxMarks() {
        return maxMarks;
    }

    public void setMaxMarks(BigDecimal maxMarks) {
        this.maxMarks = maxMarks;
    }

    public LocalDateTime getSlotCreationStart() {
        return slotCreationStart;
    }

    public void setSlotCreationStart(LocalDateTime slotCreationStart) {
        this.slotCreationStart = slotCreationStart;
    }

    public LocalDateTime getSlotCreationEnd() {
        return slotCreationEnd;
    }

    public void setSlotCreationEnd(LocalDateTime slotCreationEnd) {
        this.slotCreationEnd = slotCreationEnd;
    }

    public LocalDateTime getSlotBookingStart() {
        return slotBookingStart;
    }

    public void setSlotBookingStart(LocalDateTime slotBookingStart) {
        this.slotBookingStart = slotBookingStart;
    }

    public LocalDateTime getSlotBookingEnd() {
        return slotBookingEnd;
    }

    public void setSlotBookingEnd(LocalDateTime slotBookingEnd) {
        this.slotBookingEnd = slotBookingEnd;
    }

    public ExaminationStatus getStatus() {
        return status;
    }

    public void setStatus(ExaminationStatus status) {
        this.status = status;
    }

    public Long getExaminerId() {
        return examinerId;
    }

    public void setExaminerId(Long examinerId) {
        this.examinerId = examinerId;
    }

    public boolean isResultsPublished() {
        return resultsPublished;
    }

    public void setResultsPublished(boolean resultsPublished) {
        this.resultsPublished = resultsPublished;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }
}
