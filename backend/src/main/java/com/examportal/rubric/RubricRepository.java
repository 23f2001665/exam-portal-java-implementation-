package com.examportal.rubric;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RubricRepository extends JpaRepository<Rubric, Long> {

    List<Rubric> findByExaminationIdOrderByIdAsc(Long examinationId);
}
