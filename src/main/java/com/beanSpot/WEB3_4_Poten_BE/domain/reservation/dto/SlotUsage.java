package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto;

import java.time.LocalDateTime;

public record SlotUsage(
        Long used,
        LocalDateTime earliestHoldExpiry
) {}
