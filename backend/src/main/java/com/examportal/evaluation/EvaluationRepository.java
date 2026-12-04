package com.examportal.evaluation;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    List<Evaluation> findAllByOrderByIdAsc();

    Optional<Evaluation> findByBookingId(Long bookingId);

    @Query("""
            select e from Evaluation e join Booking b on b.id = e.bookingId
            where e.examinerId = :examinerId
              and e.status = com.examportal.evaluation.EvaluationStatus.PENDING
              and b.status = com.examportal.booking.BookingStatus.BOOKED
            order by e.id
            """)
    List<Evaluation> findPendingForExaminer(@Param("examinerId") Long examinerId);

    @Query("""
            select e from Evaluation e join Booking b on b.id = e.bookingId
            where b.examinationId = :examinationId
            order by e.id
            """)
    List<Evaluation> findByExaminationId(@Param("examinationId") Long examinationId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Evaluation e set e.examinerId = :examinerId
            where e.status = com.examportal.evaluation.EvaluationStatus.PENDING
              and e.bookingId in (select b.id from Booking b where b.examinationId = :examinationId)
            """)
    int reassignPending(@Param("examinationId") Long examinationId, @Param("examinerId") Long examinerId);
}
