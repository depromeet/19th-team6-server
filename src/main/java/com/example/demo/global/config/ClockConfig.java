package com.example.demo.global.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * "오늘" / "이번 달" 판단 기준 시각. 서버 타임존과 무관하게 한국 시간으로 계산하고, 테스트에서는 고정 Clock 으로 바꾼다.
 */
@Configuration
public class ClockConfig {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.system(SEOUL);
    }
}
