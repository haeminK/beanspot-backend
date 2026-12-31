package com.beanSpot.WEB3_4_Poten_BE.domain.cafe.dto.req;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record CafeCreateReq(

	@NotEmpty
	String name,

	@NotEmpty
	String address,

	@NotEmpty
	String phone,

	@NotEmpty
	String description,

	@NotNull
	int capacity,

	@NotEmpty
	String image,

	@jakarta.validation.constraints.PositiveOrZero(message = "The reservation fee cannot be negative.")
	@jakarta.validation.constraints.Digits(integer = 6, fraction = 2, message = "Enter a USD amount with up to two decimal places.")
	@io.swagger.v3.oas.annotations.media.Schema(description = "Reservation fee per booking in USD", example = "10.99")
	java.math.BigDecimal reservationFee
) {
}
