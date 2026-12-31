package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.validation.annotation.ValidTimePeriod;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Builder
@ValidTimePeriod
public record TimePeriodReq(
        @NotNull(message = "The start time is required.")
        @Future(message = "The start time must be in the future.")
        LocalDateTime startTime,

        @NotNull(message = "The end time is required.")
        @Future(message = "The end time must be in the future.")
        LocalDateTime endTime
) implements TimePeriod
{}
