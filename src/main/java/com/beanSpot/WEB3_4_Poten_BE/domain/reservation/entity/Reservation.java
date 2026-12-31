package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity;

import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity.Cafe;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.entity.Member;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.ReservationPostReq;
import jakarta.persistence.*;
import lombok.*;

import java.time.Duration;
import java.time.LocalDateTime;


@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(
		indexes = {
				@Index(columnList = "slot_id, status, expires_at"),
				@Index(columnList = "cafe_id"),
				@Index(columnList = "member_id")
		}
)

public class Reservation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id; // 예약 ID

    @ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cafe_id", nullable = false)
	private Cafe cafe;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Column(nullable = false)
	private LocalDateTime startTime; // 예약 시작 시간

	@Column(nullable = false)
	private Integer partySize;

	private LocalDateTime endTime;
	private String paymentIntentId;
	@Column(nullable = false, columnDefinition = "boolean default false")
	private boolean refundPending;

	public void cancel() {
		updateStatus(ReservationStatus.CANCELLED);
		refundPending = paymentIntentId != null;
	}

	public void refunded() {
		refundPending = false;
	}

	public void update(LocalDateTime start, LocalDateTime end, int size) {
		startTime = start;
		endTime = end;
		partySize = size;
	}

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ReservationStatus status; // 예약 상태 (Enum)

	// valid = true 일때 유효한 예약
	@Column(nullable = false)
	private Boolean valid;

	@Column(nullable = false, updatable = false)
	private LocalDateTime createdAt; // 생성된 시간

	@Column(nullable = false)
	private LocalDateTime updatedAt; // 마지막 수정된 시간

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "slot_id")
	private TimeSlot timeSlot;

	private LocalDateTime expiresAt;

	@Column(unique = true)
	private String stripeSessionId;

	private Long amountKrw; // Existing KRW sessions may still send webhooks.
	private Long amountCents;

	public boolean matchesPayment(String currency, long total) {
		if (amountCents != null) return "usd".equals(currency) && amountCents == total;
		return amountKrw != null && "krw".equals(currency) && amountKrw == total;
	}

	// 예약 생성 시 자동으로 createdAt, updatedAt 설정
	@PrePersist
	protected void onCreate() {
		this.createdAt = LocalDateTime.now();
		this.updatedAt = LocalDateTime.now();
		if (this.valid == null) { // valid 값이 설정되지 않았다면 기본값 설정
			this.valid = this.status.isValid();
		}
	}

	// 예약 수정 시 updatedAt 자동 갱신
	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = LocalDateTime.now();
	}

	public static Reservation of(ReservationPostReq dto, Cafe cafe, Member member, TimeSlot timeSlot, LocalDateTime expiry, long amountCents) {
		return  Reservation.builder()
				.cafe(cafe)
				.member(member)
				.timeSlot(timeSlot)
				.startTime(LocalDateTime.of(timeSlot.getDate(), timeSlot.getStartTime()))
				.endTime(timeSlot.getDate().atTime(timeSlot.getStartTime()).plusHours(1))
				.expiresAt(expiry)
				.amountCents(amountCents)
				.status(ReservationStatus.HOLD)
				.partySize(dto.getPartySize())
				.build();
	}


	public void attachCheckout(String sessionId) {
		this.stripeSessionId = sessionId;
	}

	public void paid(String intent, LocalDateTime now) {
		paymentIntentId = intent;
		if (status == ReservationStatus.HOLD && expiresAt != null && now.isBefore(expiresAt) && now.isBefore(startTime)) {
			updateStatus(ReservationStatus.CONFIRMED);
		} else {
			cancel();
		}
	}

	public boolean isOwner(Long memberId) {
		return memberId != null && member.getId().equals(memberId);
	}


	// 예약 상태 변경 메서드
	public void updateStatus(ReservationStatus newStatus) {
		this.status = newStatus;
		updateValid(newStatus);
	}

	private void updateValid(ReservationStatus newStatus) {
		this.valid = newStatus.isValid();
	}

	// (예약 시작 시간) - (현재시간) >= beforeStartMinutes 이면 true -> 변경 가능
	public boolean isModifiable(LocalDateTime now, int minutesBeforeStart, Member member) {
		return this.valid &&
				isOwner(member) &&
				(Duration.between(now, this.startTime).toMinutes() >= minutesBeforeStart);
	}

	public boolean isOwner(Member member) {
		return this.member.getId().equals(member.getId());
	}
}
