package com.examportal.slot;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findAllByOrderByIdAsc();

    List<Slot> findByExaminerIdOrderByIdAsc(Long examinerId);

    List<Slot> findByExaminationIdOrderByDateAscStartTimeAscIdAsc(Long examinationId);

    @Query("select s.examinationId from Slot s where s.id = :id")
    Optional<Long> findExaminationIdById(@Param("id") Long id);

    /** Loads the slot with a row lock ({@code SELECT ... FOR UPDATE}) so seat counts change one request at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Slot s where s.id = :id")
    Optional<Slot> findByIdForUpdate(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Slot s set s.examinerId = :examinerId where s.examinationId = :examinationId")
    int reassignExaminer(@Param("examinationId") Long examinationId, @Param("examinerId") Long examinerId);
}
