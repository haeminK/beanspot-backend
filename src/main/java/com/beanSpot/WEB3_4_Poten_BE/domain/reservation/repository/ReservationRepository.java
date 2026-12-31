package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.SlotUsage;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.Reservation;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    //이거 커서 기반 페이징 적용
    @Query("""
        SELECT r FROM Reservation r
        WHERE r.member.id = :memberId
        AND (:cursorId IS NULL OR r.id < :cursorId)
        ORDER BY r.id DESC
        LIMIT :limit
    """)
    List<Reservation> findReservationsByMemberId(
            @Param("memberId") Long memberId,
            @Param("cursorId") Long cursorId,
            @Param("limit") int limit
    );


    @Query("""
        SELECT new com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.SlotUsage(
            COALESCE(COUNT(r), 0L),
            MIN(CASE
                WHEN r.status = :hold THEN r.expiresAt
                ELSE NULL
            END)
        )
        FROM Reservation r
        WHERE r.timeSlot.id = :slotId
          AND (
              r.status = :confirmed
              OR (r.status = :hold AND r.expiresAt > :now)
          )
        """)
    SlotUsage getSlotUsage(
            @Param("slotId") Long slotId,
            @Param("now") LocalDateTime now,
            @Param("hold") ReservationStatus hold,
            @Param("confirmed") ReservationStatus confirmed
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    java.util.Optional<Reservation> lockById(@Param("id") Long id);

    List<Reservation> findTop100ByStatusAndExpiresAtLessThanEqual(ReservationStatus status, LocalDateTime now);

    List<Reservation> findTop50ByRefundPendingTrueOrderByUpdatedAtAsc();

    @Query("select r from Reservation r where r.cafe.cafeId = :cafeId and r.startTime < :endTime and r.endTime > :startTime")
    List<Reservation> getOverlappingReservations(@Param("cafeId") long cafeId,
            @Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    //특정카페 날짜별로 조회
    @Query("""
    SELECT r FROM Reservation r
    WHERE r.cafe.id = :cafeId
    AND (r.startTime < :endTime AND :startTime <= r.startTime)
    ORDER BY r.startTime
    """)
    List<Reservation> findByCafeIdAndDate(
            @Param("cafeId") Long cafeId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );
}
