package com.example.sampleec.presentation.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 文字列の長さを UTF-8 のバイト数で制限する。
 * {@code @Size} は文字数で数えるため、日本語などのマルチバイト文字ではバイト数の上限を守れない。
 * null は検証しない（必須チェックは {@code @NotBlank} などと組み合わせる）。
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {

    /** 許容する最大バイト数（UTF-8）。 */
    int value();

    String message() default "{value} バイト以内で入力してください";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
