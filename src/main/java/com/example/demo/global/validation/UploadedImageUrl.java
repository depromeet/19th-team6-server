package com.example.demo.global.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 사진 업로드 API 로 받은 주소({image.public-base-url}/...)만 허용한다. null 은 통과 (필수 여부는 @NotNull 로).
 * image.public-base-url 이 비어 있으면 검사하지 않는다 (URL 형식은 @Pattern 이 검사).
 */
@Documented
@Constraint(validatedBy = UploadedImageUrlValidator.class)
@Target({ElementType.FIELD, ElementType.TYPE_USE, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface UploadedImageUrl {

    String message() default "사진 업로드로 받은 주소만 넣을 수 있어요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
