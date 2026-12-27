package com.example.demo.global.jackson;

import com.example.demo.global.config.ClockConfig;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdScalarSerializer;

/**
 * 모든 API 응답과 웹소켓 메시지의 LocalDateTime 을 ISO8601 오프셋 형식 {@code yyyy-MM-dd'T'HH:mm:ssXXX} 로 내보낸다.
 * (예: {@code 2027-01-20T04:48:05+09:00}, 소수점 없음) 서버의 LocalDateTime 은 모두 Asia/Seoul 기준이므로 +09:00 을 붙인다.
 * 스프링이 만든 ObjectMapper(JsonMapper) 에 전역으로 등록되므로 MVC 응답과 웹소켓 전송({@code ChatRealtimeDispatcher})에 함께 적용된다.
 * 요청 파싱은 {@link LocalDateTimeJsonDeserializer} 참고.
 */
@JacksonComponent
public class LocalDateTimeJsonSerializer extends StdScalarSerializer<LocalDateTime> {

    public static final String PATTERN = "yyyy-MM-dd'T'HH:mm:ssXXX";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern(PATTERN);

    public LocalDateTimeJsonSerializer() {
        super(LocalDateTime.class);
    }

    @Override
    public void serialize(LocalDateTime value, JsonGenerator gen, SerializationContext ctxt)
            throws JacksonException {
        gen.writeString(FORMATTER.format(value.atZone(ClockConfig.SEOUL)));
    }
}
