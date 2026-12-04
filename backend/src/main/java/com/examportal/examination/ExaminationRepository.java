package com.examportal.examination;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ExaminationRepository
        extends JpaRepository<Examination, Long>, JpaSpecificationExecutor<Examination> {
}
