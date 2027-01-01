package com.example.demo.service.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.member.BlockedMemberResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.config.ClockConfig;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.repository.member.MemberRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 DB(H2)에서 차단 · 해제 · 목록을 검증한다. 차단은 북마크처럼 트랜잭션 없이 저장하므로(동시 요청도 성공으로 본다)
 * 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BlockService.class, JpaAuditingConfig.class, ClockConfig.class})
class BlockServiceJpaTest {

    @Autowired
    private BlockService blockService;
    @Autowired
    private MemberBlockRepository blockRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long aId;
    private Long bId;
    private Long cId;

    @BeforeEach
    void setUp() {
        aId = saveMember("a", "에이");
        bId = saveMember("b", "비");
        cId = saveMember("c", null);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from member_block");
        jdbcTemplate.update("delete from member");
    }

    @Test
    void 차단하면_목록에_보이고_다시_차단해도_한_번만_저장된다() {
        blockService.block(aId, bId);
        blockService.block(aId, bId);

        assertThat(blockRepository.count()).isEqualTo(1);
        assertThat(blockService.isBlocked(aId, bId)).isTrue();
        // 한쪽 방향
        assertThat(blockService.isBlocked(bId, aId)).isFalse();
        assertThat(blockService.getBlocks(aId)).extracting(BlockedMemberResponse::memberId, BlockedMemberResponse::communityNickname)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(bId, "비"));
        assertThat(blockService.getBlocks(bId)).isEmpty();
    }

    @Test
    void 차단_목록은_최근_차단_순이고_커뮤니티_닉네임이_없으면_null() {
        blockService.block(aId, bId);
        blockService.block(aId, cId);
        jdbcTemplate.update("update member_block set created_at = ? where blocked_id = ?",
                LocalDateTime.of(2026, 12, 1, 9, 0), bId);
        jdbcTemplate.update("update member_block set created_at = ? where blocked_id = ?",
                LocalDateTime.of(2026, 12, 2, 9, 0), cId);

        List<BlockedMemberResponse> blocks = blockService.getBlocks(aId);

        assertThat(blocks).extracting(BlockedMemberResponse::memberId).containsExactly(cId, bId);
        assertThat(blocks.get(0).communityNickname()).isNull();
        assertThat(blocks.get(0).blockedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 9, 0));
    }

    @Test
    void 동시에_차단해도_한_번만_저장되고_모두_성공한다() throws Exception {
        int threads = 6;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                start.await();
                blockService.block(aId, bId);
                return null;
            }));
        }
        start.countDown();
        List<Throwable> failures = new ArrayList<>();
        for (Future<?> future : futures) {
            try {
                future.get(10, TimeUnit.SECONDS);
            } catch (Exception e) {
                failures.add(e);
            }
        }
        executor.shutdown();

        assertThat(failures).isEmpty();
        assertThat(blockRepository.count()).isEqualTo(1);
    }

    @Test
    void 해제하면_지워지고_차단하지_않은_사람을_해제해도_성공한다() {
        blockService.block(aId, bId);

        blockService.unblock(aId, bId);
        blockService.unblock(aId, bId);
        blockService.unblock(aId, cId);

        assertThat(blockRepository.count()).isZero();
        assertThat(blockService.isBlocked(aId, bId)).isFalse();
    }

    @Test
    void 자기_자신은_차단할_수_없다() {
        assertError(() -> blockService.block(aId, aId), MemberErrorCode.CANNOT_BLOCK_SELF);
        assertThat(blockRepository.count()).isZero();
    }

    @Test
    void 없거나_탈퇴한_회원은_차단할_수_없다() {
        Member withdrawn = memberRepository.findById(cId).orElseThrow();
        withdrawn.withdraw(LocalDateTime.now());
        memberRepository.save(withdrawn);

        assertError(() -> blockService.block(aId, 999_999L), MemberErrorCode.MEMBER_NOT_FOUND);
        assertError(() -> blockService.block(aId, cId), MemberErrorCode.MEMBER_NOT_FOUND);
        assertThat(blockRepository.count()).isZero();
    }

    private Long saveMember(String name, String communityNickname) {
        Member member = Member.create(Provider.KAKAO, "block-" + name + "-" + System.nanoTime(), name, null);
        if (communityNickname != null) {
            member.updateCommunityNickname(communityNickname);
        }
        return memberRepository.save(member).getId();
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
        });
    }
}
