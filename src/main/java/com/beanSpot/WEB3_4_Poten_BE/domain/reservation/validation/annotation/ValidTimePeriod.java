package com.beanSpot.WEB3_4_Poten_BE.domain.reservation.validation.annotation;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.validation.validator.TimePeriodValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.TYPE}) // DTO 클래스에 적용
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TimePeriodValidator.class)
@Documented
public @interface ValidTimePeriod {
    String message() default "The end time must be at least 30 minutes after the start time.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
