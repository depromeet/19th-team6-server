package com.example.demo.global.validation;

import com.example.demo.client.s3.ImageProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.ObjectProvider;

/** Spring 이 만들어 주입한다. ImageProperties 빈이 없는 슬라이스 테스트에서는 public-base-url 이 빈 것과 같다. */
public class UploadedImageUrlValidator implements ConstraintValidator<UploadedImageUrl, String> {

    private final ObjectProvider<ImageProperties> imageProperties;

    public UploadedImageUrlValidator(ObjectProvider<ImageProperties> imageProperties) {
        this.imageProperties = imageProperties;
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        ImageProperties properties = imageProperties.getIfAvailable();
        if (properties == null || !properties.hasPublicBaseUrl()) {
            return true;
        }
        return properties.isUploadedImageUrl(value);
    }
}
