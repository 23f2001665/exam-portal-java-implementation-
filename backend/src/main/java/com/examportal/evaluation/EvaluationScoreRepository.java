package com.examportal.evaluation;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationScoreRepository extends JpaRepository<EvaluationScore, Long> {

    List<EvaluationScore> findByEvaluationIdInOrderByRubricIdAsc(Collection<Long> evaluationIds);
}
