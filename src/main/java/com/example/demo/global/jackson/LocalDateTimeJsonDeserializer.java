package com.example.demo.global.jackson;

import com.example.demo.global.config.ClockConfig;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;

/**
 * 요청의 LocalDateTime 파싱. 오프셋이 있는 값({@code +09:00}, {@code Z} 등)은 Asia/Seoul 시각으로 바꿔 받고,
 * 오프셋이 없는 기존 형식({@code 2026-12-20T10:15:30}, 소수점 · 초 생략 포함)은 그대로 한국 시간으로 받는다.
 */
@JacksonComponent
public class LocalDateTimeJsonDeserializer extends LocalDateTimeDeserializer {

    public LocalDateTimeJsonDeserializer() {
        super();
    }

    @Override
    protected LocalDateTime _fromString(JsonParser p, DeserializationContext ctxt, String string)
            throws JacksonException {
        String value = string.trim();
        if (!hasOffset(value)) {
            return super._fromString(p, ctxt, string);
        }
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(ClockConfig.SEOUL).toLocalDateTime();
        } catch (DateTimeException e) {
            return _handleDateTimeException(ctxt, e, value);
        }
    }

    /** 시각 부분('T' 뒤)에 Z 또는 +/- 오프셋이 붙어 있는지 */
    private static boolean hasOffset(String value) {
        int t = value.indexOf('T');
        if (t < 0) {
            return false;
        }
        String time = value.substring(t + 1);
        return time.endsWith("Z") || time.endsWith("z") || time.indexOf('+') >= 0 || time.indexOf('-') >= 0;
    }
}
