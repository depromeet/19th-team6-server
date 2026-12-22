package com.example.demo.global.jackson;

import java.time.format.DateTimeFormatter;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;

/**
 * 모든 API 응답과 웹소켓 메시지의 LocalDateTime 을 소수점 없이 {@code yyyy-MM-dd'T'HH:mm:ss} 로 내보낸다.
 * 스프링이 만든 ObjectMapper(JsonMapper) 에 전역으로 등록되므로 MVC 응답과 웹소켓 전송({@code ChatRealtimeDispatcher})에 함께 적용된다.
 * 직렬화만 바꾸고 요청 파싱(역직렬화)은 기본 ISO 형식(소수점 허용) 그대로다.
 */
@JacksonComponent
public class LocalDateTimeJsonSerializer extends LocalDateTimeSerializer {

    public static final String PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    public LocalDateTimeJsonSerializer() {
        super(DateTimeFormatter.ofPattern(PATTERN));
    }
}
