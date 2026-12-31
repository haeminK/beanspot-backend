package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.validation.validator;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.TimePeriod;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.dto.req.TimePeriodReq;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.validation.annotation.ValidTimePeriod;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Duration;
import java.time.LocalDateTime;

public class TimePeriodValidator implements ConstraintValidator<ValidTimePeriod, TimePeriod> {

    @Override
    public boolean isValid(TimePeriod dto, ConstraintValidatorContext context) {
        if (dto == null) {
            customMessageForViolation(context, "A time range is required.");
            return false;
        }

        LocalDateTime startTime = dto.startTime();
        LocalDateTime endTime = dto.endTime();

        if (!startTime.toLocalDate().equals(endTime.toLocalDate())) {
            customMessageForViolation(context, "Start and end times must be on the same day.");
            return false;
        }

        if (startTime.isAfter(endTime)) {
            customMessageForViolation(context, "The start time cannot be later than the end time.");
            return false;
        }

        if (Duration.between(startTime, endTime).toMinutes() < 30) {
            customMessageForViolation(context, "The time range must be at least 30 minutes.");
            return false;
        }

        return true;
    }

    private void customMessageForViolation(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message)
                .addConstraintViolation();
    }
}
