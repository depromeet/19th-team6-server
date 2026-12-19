package com.example.demo.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * @CreatedDate / @LastModifiedDate 가 JVM 시간대가 아니라 주입된 Clock(Asia/Seoul) 기준으로 채워지는지 확인한다.
 * EC2 처럼 JVM 기본 시간대가 UTC 여도 한국 시간이 저장돼야 한다.
 */
@DataJpaTest
@Import({JpaAuditingConfig.class, JpaAuditingConfigTest.ClockConfig.class})
class JpaAuditingConfigTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    /** 2026-12-18 15:30 (KST) = 06:30 (UTC) */
    private static final Instant START = Instant.parse("2026-12-18T06:30:00Z");
    private static final LocalDateTime SEOUL_START = LocalDateTime.of(2026, 12, 18, 15, 30);

    static class MovableClock extends Clock {
        private volatile Instant instant = START;

        @Override
        public ZoneId getZone() {
            return SEOUL;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        MovableClock clock() {
            return new MovableClock();
        }
    }

    @Autowired
    private TestEntityManager em;
    @Autowired
    private MovableClock clock;

    private TimeZone originalTimeZone;

    @BeforeEach
    void useUtcJvm() {
        originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        clock.instant = START;
    }

    @AfterEach
    void restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone);
    }

    @Test
    void JVM이_UTC여도_createdAt_updatedAt은_한국_시간으로_저장된다() {
        Member member = em.persistFlushFind(Member.create(Provider.KAKAO, "audit", "닉네임", null));

        assertThat(member.getCreatedAt()).isEqualTo(SEOUL_START);
        assertThat(member.getUpdatedAt()).isEqualTo(SEOUL_START);
    }

    @Test
    void 수정하면_updatedAt만_Clock_기준으로_바뀐다() {
        Member member = em.persistAndFlush(Member.create(Provider.KAKAO, "audit", "닉네임", null));

        clock.instant = START.plus(Duration.ofHours(2));
        member.updateProfile("새 닉네임", null);
        em.flush();
        em.clear();

        Member found = em.find(Member.class, member.getId());
        assertThat(found.getCreatedAt()).isEqualTo(SEOUL_START);
        assertThat(found.getUpdatedAt()).isEqualTo(SEOUL_START.plusHours(2));
    }

    @Test
    void 엔티티_리스너를_직접_단_GroupMember의_joinedAt도_한국_시간() {
        Member member = em.persist(Member.create(Provider.KAKAO, "audit", "닉네임", null));
        GroupRoom group = em.persist(GroupRoom.create("방", null, "AUDT0001"));

        GroupMember groupMember = em.persistFlushFind(GroupMember.create(group, member));

        assertThat(groupMember.getJoinedAt()).isEqualTo(SEOUL_START);
        assertThat(group.getCreatedAt()).isEqualTo(SEOUL_START);
    }
}
