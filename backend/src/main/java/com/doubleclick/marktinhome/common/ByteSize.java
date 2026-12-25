package com.doubleclick.marktinhome.common;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.*;
import java.nio.charset.StandardCharsets;

/** The UTF-8 encoding of the value must not exceed {@code max} bytes (BCrypt rejects more than 72). */
@Documented
@Constraint(validatedBy = ByteSize.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ByteSize {

    int max() default 72;

    String message() default "The password is too long.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ByteSize, String> {
        private int max;

        @Override
        public void initialize(ByteSize a) {
            this.max = a.max();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext ctx) {
            return value == null || value.getBytes(StandardCharsets.UTF_8).length <= max;
        }
    }
}
