package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Builder
public record TimeSlotsReq(
        @NotNull(message = "The reservation date is required.")
        @jakarta.validation.constraints.FutureOrPresent(message = "The reservation date must be today or later.")
        LocalDate selectedDate,

        @NotNull(message = "Party size is required.")
        @Min(value = 1, message = "Party size must be at least one.")
        Integer partySize
) {}
