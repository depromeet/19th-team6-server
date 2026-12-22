package com.example.demo.service.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.group.ExpenseRankResponse;
import com.example.demo.dto.group.ExpenseRankingResponse;
import com.example.demo.dto.group.GroupDailyExpenseResponse;
import com.example.demo.dto.group.GroupMemberExpenseResponse;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 실제 DB(H2)에서 그룹 서랍 소비내역과 어제의 소비왕을 검증한다.
 * 고정 시각은 2026-12-20 00:30 KST(= 2026-12-19 15:30 UTC)라, UTC 로 계산하면 오늘 / 어제가 하루씩 어긋난다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({GroupExpenseService.class, GroupMemberValidator.class, JpaAuditingConfig.class,
        GroupExpenseServiceJpaTest.FixedClockConfig.class})
class GroupExpenseServiceJpaTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-19T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired
    private GroupExpenseService groupExpenseService;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private GroupRoom group;
    private Long me;

    @BeforeEach
    void setUp() {
        group = GroupRoom.create("절약방", null, "SAVE4821");
        em.persist(group);
        me = join("me", LocalDate.of(2026, 12, 1));
    }

    // ---- 소비내역 ----

    @Test
    void 날짜는_최신순이고_오늘만_isToday다() {
        List<GroupDailyExpenseResponse> days = dailyExpenses(TODAY.minusDays(2), TODAY);

        assertThat(days).extracting(GroupDailyExpenseResponse::date)
                .containsExactly(TODAY, YESTERDAY, TODAY.minusDays(2));
        assertThat(days).extracting(GroupDailyExpenseResponse::isToday).containsExactly(true, false, false);
    }

    @Test
    void 멤버는_지출_많은_순이고_동점은_memberId_순_기록_없는_멤버는_맨_뒤다() {
        Long big = join("big", LocalDate.of(2026, 12, 1));
        Long tieA = join("tieA", LocalDate.of(2026, 12, 1));
        Long tieB = join("tieB", LocalDate.of(2026, 12, 1));
        Long incomeOnly = join("incomeOnly", LocalDate.of(2026, 12, 1));
        Long cleared = join("cleared", LocalDate.of(2026, 12, 1));
        summary(big, TODAY, 30000, 0);
        summary(tieB, TODAY, 5000, 0);
        summary(tieA, TODAY, 5000, 1000);
        summary(incomeOnly, TODAY, 0, 2500000);
        summary(cleared, TODAY, 0, 0);

        List<GroupMemberExpenseResponse> members = dailyExpenses(TODAY, TODAY).get(0).members();

        assertThat(members).extracting(GroupMemberExpenseResponse::memberId)
                .containsExactly(big, tieA, tieB, incomeOnly, me, cleared);
        assertThat(members).extracting(GroupMemberExpenseResponse::expense)
                .containsExactly(30000L, 5000L, 5000L, 0L, 0L, 0L);
        assertThat(members).extracting(GroupMemberExpenseResponse::recorded)
                .containsExactly(true, true, true, true, false, false);
        assertThat(members).filteredOn(GroupMemberExpenseResponse::isMe)
                .extracting(GroupMemberExpenseResponse::memberId).containsExactly(me);
    }

    @Test
    void 수입만_있는_날은_기록_있음_지출_0원이고_내역을_다_지운_날은_기록_없음이다() {
        summary(me, TODAY, 0, 50000);
        summary(me, YESTERDAY, 0, 0);

        List<GroupDailyExpenseResponse> days = dailyExpenses(YESTERDAY, TODAY);

        GroupMemberExpenseResponse incomeOnly = days.get(0).members().get(0);
        assertThat(incomeOnly.recorded()).isTrue();
        assertThat(incomeOnly.expense()).isZero();
        GroupMemberExpenseResponse cleared = days.get(1).members().get(0);
        assertThat(cleared.recorded()).isFalse();
        assertThat(cleared.expense()).isZero();
    }

    @Test
    void 일일소비_공유를_끈_멤버는_빠진다() {
        Long hidden = join("hidden", LocalDate.of(2026, 12, 1));
        disableDailyShare(hidden);
        summary(hidden, TODAY, 99000, 0);

        assertThat(dailyExpenses(TODAY, TODAY).get(0).members())
                .extracting(GroupMemberExpenseResponse::memberId).containsExactly(me);
    }

    @Test
    void 가입하기_전_날짜에는_빠지고_가입한_날부터_나온다() {
        Long newcomer = join("newcomer", YESTERDAY);
        summary(newcomer, TODAY.minusDays(2), 70000, 0);
        summary(newcomer, YESTERDAY, 3000, 0);

        List<GroupDailyExpenseResponse> days = dailyExpenses(TODAY.minusDays(2), TODAY);

        assertThat(memberIds(days.get(0))).contains(newcomer);
        assertThat(days.get(1).members()).filteredOn(m -> m.memberId().equals(newcomer))
                .extracting(GroupMemberExpenseResponse::expense).containsExactly(3000L);
        assertThat(memberIds(days.get(2))).doesNotContain(newcomer);
    }

    @Test
    void 기간은_31일까지_되고_from_to_역전_미래_31일_초과는_400이다() {
        assertThat(dailyExpenses(TODAY.minusDays(30), TODAY)).hasSize(31);

        assertInvalidInput(() -> dailyExpenses(TODAY, YESTERDAY));
        assertInvalidInput(() -> dailyExpenses(TODAY, TODAY.plusDays(1)));
        assertInvalidInput(() -> dailyExpenses(TODAY.minusDays(31), TODAY));
    }

    @Test
    void 멤버가_아니면_403_없는_그룹이면_404다() {
        Long stranger = newMember("stranger");

        assertErrorCode(() -> groupExpenseService.getDailyExpenses(group.getId(), stranger, TODAY, TODAY),
                GroupErrorCode.NOT_GROUP_MEMBER);
        assertErrorCode(() -> groupExpenseService.getYesterdayRanking(group.getId(), stranger),
                GroupErrorCode.NOT_GROUP_MEMBER);
        assertErrorCode(() -> groupExpenseService.getYesterdayRanking(-1L, me), GroupErrorCode.GROUP_NOT_FOUND);
    }

    // ---- 어제의 소비왕 ----

    @Test
    void 어제는_서울_시간_기준이다() {
        summary(me, YESTERDAY, 1000, 0);
        summary(me, TODAY.minusDays(2), 9000, 0);

        ExpenseRankingResponse ranking = groupExpenseService.getYesterdayRanking(group.getId(), me);

        assertThat(ranking.date()).isEqualTo(YESTERDAY);
        assertThat(ranking.rankings()).extracting(ExpenseRankResponse::expense).containsExactly(1000L);
    }

    @Test
    void 동점은_같은_순위이고_다음_순위는_건너뛰며_0원은_빠진다() {
        Long a = join("a", LocalDate.of(2026, 12, 1));
        Long b = join("b", LocalDate.of(2026, 12, 1));
        Long c = join("c", LocalDate.of(2026, 12, 1));
        Long zero = join("zero", LocalDate.of(2026, 12, 1));
        summary(b, YESTERDAY, 20000, 0);
        summary(a, YESTERDAY, 20000, 0);
        summary(c, YESTERDAY, 8000, 0);
        summary(me, YESTERDAY, 8000, 0);
        summary(zero, YESTERDAY, 0, 30000);

        List<ExpenseRankResponse> rankings = groupExpenseService.getYesterdayRanking(group.getId(), me).rankings();

        assertThat(rankings).extracting(ExpenseRankResponse::memberId).containsExactly(a, b, me, c);
        assertThat(rankings).extracting(ExpenseRankResponse::rank).containsExactly(1, 1, 3, 3);
        assertThat(rankings).extracting(ExpenseRankResponse::isMe).containsExactly(false, false, true, false);
    }

    @Test
    void 최대_9명이고_경계의_동점은_memberId_순으로_자른다() {
        List<Long> members = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Long id = join("m" + i, LocalDate.of(2026, 12, 1));
            members.add(id);
            summary(id, YESTERDAY, i < 8 ? 10000 - i : 500, 0);
        }

        List<ExpenseRankResponse> rankings = groupExpenseService.getYesterdayRanking(group.getId(), me).rankings();

        assertThat(rankings).hasSize(9);
        assertThat(rankings.get(8).memberId()).isEqualTo(members.get(8));
        assertThat(rankings.get(8).rank()).isEqualTo(9);
    }

    @Test
    void 공유를_끈_멤버와_어제_이후_가입한_멤버는_순위에서_빠진다() {
        Long hidden = join("hidden", LocalDate.of(2026, 12, 1));
        disableDailyShare(hidden);
        Long joinedToday = join("joinedToday", TODAY);
        Long joinedYesterday = join("joinedYesterday", YESTERDAY);
        summary(hidden, YESTERDAY, 50000, 0);
        summary(joinedToday, YESTERDAY, 40000, 0);
        summary(joinedYesterday, YESTERDAY, 30000, 0);

        assertThat(groupExpenseService.getYesterdayRanking(group.getId(), me).rankings())
                .extracting(ExpenseRankResponse::memberId).containsExactly(joinedYesterday);
    }

    // ---- 쿼리 수 ----

    @Test
    void 쿼리_수는_멤버_수와_기간에_상관없이_일정하다() {
        Long friend = join("friend", LocalDate.of(2026, 12, 1));
        summary(friend, TODAY, 1000, 0);
        long fewDaily = countQueries(() -> dailyExpenses(TODAY, TODAY));
        long fewRanking = countQueries(() -> groupExpenseService.getYesterdayRanking(group.getId(), me));

        for (int i = 0; i < 6; i++) {
            Long id = join("more" + i, LocalDate.of(2026, 12, 1));
            summary(id, TODAY, 1000 + i, 0);
            summary(id, YESTERDAY, 1000 + i, 0);
        }
        long manyDaily = countQueries(() -> dailyExpenses(TODAY.minusDays(30), TODAY));
        long manyRanking = countQueries(() -> groupExpenseService.getYesterdayRanking(group.getId(), me));

        assertThat(manyDaily).isEqualTo(fewDaily).isLessThanOrEqualTo(3);
        assertThat(manyRanking).isEqualTo(fewRanking).isLessThanOrEqualTo(3);
    }

    // ---- helpers ----

    private List<GroupDailyExpenseResponse> dailyExpenses(LocalDate from, LocalDate to) {
        return groupExpenseService.getDailyExpenses(group.getId(), me, from, to);
    }

    private static List<Long> memberIds(GroupDailyExpenseResponse day) {
        return day.members().stream().map(GroupMemberExpenseResponse::memberId).toList();
    }

    private Long newMember(String name) {
        Member member = Member.create(Provider.KAKAO, name + "-" + System.nanoTime(), name, null);
        em.persist(member);
        return member.getId();
    }

    /** 멤버를 만들어 그룹에 넣고 가입 시각을 joinedOn 정오로 바꾼다. */
    private Long join(String name, LocalDate joinedOn) {
        Long memberId = newMember(name);
        GroupMember groupMember = GroupMember.create(group, em.find(Member.class, memberId));
        em.persist(groupMember);
        em.flush();
        jdbcTemplate.update("update group_member set joined_at = ? where id = ?",
                joinedOn.atTime(12, 0), groupMember.getId());
        em.clear();
        group = em.find(GroupRoom.class, group.getId());
        return memberId;
    }

    private void disableDailyShare(Long memberId) {
        jdbcTemplate.update("update group_member set daily_share_enabled = false where member_id = ?", memberId);
    }

    private void summary(Long memberId, LocalDate date, long expense, long income) {
        jdbcTemplate.update("insert into daily_summary (member_id, date, expense, income) values (?, ?, ?, ?)",
                memberId, date, expense, income);
    }

    private long countQueries(Runnable action) {
        em.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private static void assertInvalidInput(Runnable action) {
        assertErrorCode(action, CommonErrorCode.INVALID_INPUT_VALUE);
    }

    private static void assertErrorCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
