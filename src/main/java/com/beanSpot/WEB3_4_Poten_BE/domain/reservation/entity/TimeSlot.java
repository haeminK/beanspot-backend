package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity;

import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimeSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id; // 예약 슬롯 ID (예약 ID가 아니라 슬롯 자체의 ID)

    @Column(nullable = false)
    private LocalDate date; // 예약 날짜

    @Column(nullable = false)
    private LocalTime startTime; // 시작 시간

    @Column(nullable = false)
    private int minSeatCapacity;

    @Column(nullable = false)
    private int maxSeatCapacity;

    @Column(nullable = false)
    private int maxQuantity;

    @Column(nullable = false)
    private int curQuantity;

//    @Column(nullable = false)
//    private boolean occupied;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cafe_id", nullable = false) // 카페 ID (FK)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Cafe cafe; // 해당 슬롯이 속한 카페 객체 (실제 Cafe 엔티티와 매핑)

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt; // 생성 일시

    // 엔티티가 영속화되기 전에 호출되어 createdAt을 설정
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
