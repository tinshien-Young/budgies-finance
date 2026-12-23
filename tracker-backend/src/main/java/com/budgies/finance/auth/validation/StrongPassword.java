package com.budgies.finance.auth.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

// Password must satisfy PasswordPolicy: length bounds plus a minimum character-class mix.
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
public @interface StrongPassword {

    String message() default "Password does not meet the security requirements.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
