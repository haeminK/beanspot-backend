package com.beanSpot.WEB3_4_Poten_BE.domain.cafe.entity;

import com.beanSpot.WEB3_4_Poten_BE.domain.application.entity.Application;
import com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.req.CafeUpdateReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.member.entity.Member;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Builder
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public class Cafe {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long cafeId;

	@ManyToOne
	@JoinColumn(name = "owner_id")
	private Member owner;

	@OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
	@JoinColumn(name = "application_id", unique = true)
	private Application application;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String address;

	@Column(nullable = false)
	private Double latitude;

	@Column(nullable = false)
	private Double longitude;

	@Column(nullable = false)
	private String phone;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "image_filename", columnDefinition = "TEXT")
	private String image;

	// Preserve the old column until the owner explicitly sets a USD price.
	@Column(name = "reservation_fee", nullable = false, columnDefinition = "decimal(19, 2) default 0")
	@Builder.Default
	private BigDecimal legacyFeeKrw = BigDecimal.ZERO;

	@Column(name = "reservation_fee_usd", precision = 8, scale = 2)
	private BigDecimal reservationFee;

	public BigDecimal getReservationFee() {
		if (reservationFee == null && (legacyFeeKrw == null || legacyFeeKrw.signum() == 0)) {
			return BigDecimal.ZERO;
		}
		return reservationFee;
	}

	@Column
	private int capacity;

	@Column(nullable = false)
	private boolean hot;

	@Column(nullable = false)
	private boolean disabled = false;

	public void update(CafeUpdateReq request) {
		if (request.reservationFee() != null) {
			this.reservationFee = request.reservationFee();
		}
		if (request.name() != null) {
			this.name = request.name();
		}
		if (request.address() != null) {
			this.address = request.address();
		}
		if (request.phone() != null) {
			this.phone = request.phone();
		}
		if (request.description() != null) {
			this.description = request.description();
		}
		if (request.description() != null) {
			this.capacity = request.capacity();
		}
		if (request.image() != null) {
			this.image = request.image();
		}
    
		this.updatedAt = LocalDateTime.now();
	}

	public void disable() {
		this.disabled = true;
		this.updatedAt = LocalDateTime.now();
	}
}


