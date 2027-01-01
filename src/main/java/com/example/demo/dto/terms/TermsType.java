package com.example.demo.dto.terms;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** 약관 종류. 각 값은 resourcePath (classpath) 에서 읽는다. */
public enum TermsType {

    SERVICE("terms/service.json"),
    PRIVACY("terms/privacy.json"),
    ;

    private final String resourcePath;

    TermsType(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    public String resourcePath() {
        return resourcePath;
    }

    /** 대소문자 구분 없이 찾는다. 없는 값이면 빈 Optional. */
    public static Optional<TermsType> find(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String upper = value.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(type -> type.name().equals(upper)).findFirst();
    }
}
