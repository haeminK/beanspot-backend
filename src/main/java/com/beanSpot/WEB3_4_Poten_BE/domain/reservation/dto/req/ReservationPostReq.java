package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;


@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
@Getter
@Setter
@Builder
public class ReservationPostReq {

	@NotNull(message = "Slot ID is required.")
	@Min(value = 1, message = "Slot ID must be at least one.")
	private Long slotId;

	@NotNull(message = "Party size is required.")
	@Min(value = 1, message = "Party size must be at least one.")
	private Integer partySize;
}
