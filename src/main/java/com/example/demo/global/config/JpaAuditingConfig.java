package com.example.demo.global.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * JPA Auditing. @CreatedDate / @LastModifiedDate 는 기본적으로 JVM 시간대(EC2 는 UTC)를 쓰므로,
 * 주입된 Clock(Asia/Seoul) 기준 시각을 쓰도록 DateTimeProvider 를 지정한다. (closesAt 등 다른 시각과 같은 기준)
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = JpaAuditingConfig.DATE_TIME_PROVIDER)
public class JpaAuditingConfig {

    public static final String DATE_TIME_PROVIDER = "auditingDateTimeProvider";

    @Bean(DATE_TIME_PROVIDER)
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
