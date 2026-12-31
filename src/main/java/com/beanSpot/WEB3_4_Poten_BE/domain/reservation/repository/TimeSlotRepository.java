package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.ReservationStatus;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.TimeSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {
    Optional<TimeSlot> findFirstByCafe_CafeIdAndDateAndStartTime(Long cafeId, LocalDate date, java.time.LocalTime startTime);

    @Query("""
        select t from TimeSlot t where t.cafe.cafeId = :cafeId and t.date = :slotDate
        and t.cafe.disabled = false
        and (t.cafe.reservationFee is not null or coalesce(t.cafe.legacyFeeKrw, 0) = 0)
        and (coalesce(t.cafe.reservationFee, 0) = 0 or t.date > :cutoffDate
             or (t.date = :cutoffDate and t.startTime >= :cutoffTime))
        and :capacity between t.minSeatCapacity and t.maxSeatCapacity
        and (t.date > :today or (t.date = :today and t.startTime > :now))
        and t.maxQuantity > (select count(r) from Reservation r where r.timeSlot = t
            and (r.status = CONFIRMED or (r.status = HOLD and r.expiresAt > :timestamp)))
        order by t.startTime
        """)
    List<TimeSlot> findAvailableTimeSlots(Long cafeId, LocalDate slotDate, int capacity,
            LocalDate today, java.time.LocalTime now, java.time.LocalDateTime timestamp,
            LocalDate cutoffDate, java.time.LocalTime cutoffTime);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TimeSlot t WHERE t.id = :id")
    Optional<TimeSlot> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select t from TimeSlot t
        where t.id = (select r.timeSlot.id from Reservation r where r.id = :reservationId)
        """)
    Optional<TimeSlot> lockByReservationId(@Param("reservationId") Long reservationId);
}
