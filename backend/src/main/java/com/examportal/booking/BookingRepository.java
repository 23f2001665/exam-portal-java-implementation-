package com.examportal.booking;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.examportal.user.User;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findAllByOrderByIdAsc();

    List<Booking> findByStudentIdOrderByIdAsc(Long studentId);

    List<Booking> findByExaminationIdOrderByIdAsc(Long examinationId);

    @Query("select b.id from Booking b where b.examinationId = :examinationId and b.studentId = :studentId")
    Optional<Long> findIdByExaminationAndStudent(@Param("examinationId") Long examinationId,
            @Param("studentId") Long studentId);

    /** Loads the booking with a row lock so cancel, reschedule and evaluate cannot interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select b from Booking b join Slot s on s.id = b.slotId
            where s.examinerId = :examinerId and b.status = :status
            order by b.id
            """)
    List<Booking> findByExaminerAndStatus(@Param("examinerId") Long examinerId,
            @Param("status") BookingStatus status);

    /** Students holding a booking that was not cancelled, whether still upcoming or already evaluated. */
    @Query("""
            select u from User u join Booking b on b.studentId = u.id
            where b.examinationId = :examinationId and b.status <> com.examportal.booking.BookingStatus.CANCELLED
            order by u.id
            """)
    List<User> findBookedStudents(@Param("examinationId") Long examinationId);
}
