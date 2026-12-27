package com.example.demo.service.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.stats.CategoryStatsResponse;
import com.example.demo.dto.stats.MonthlyStatsResponse;
import com.example.demo.dto.stats.ShouldIBuyStatsResponse;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.stats.StatsErrorCode;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.transaction.TransactionCategoryRepository;
import com.example.demo.service.transaction.DefaultCategoryInitializer;
import com.example.demo.service.transaction.LedgerService;
import com.example.demo.service.transaction.SummaryRowCreator;
import com.example.demo.service.transaction.SummaryService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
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

/**
 * 실제 DB(H2)에서 통계 탭 계산을 검증한다. "오늘" 은 MutableClock(Asia/Seoul)으로 바꿔 가며 확인한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({StatsService.class, LedgerService.class, SummaryService.class, SummaryRowCreator.class,
        DefaultCategoryInitializer.class, JpaAuditingConfig.class, StatsServiceJpaTest.ClockConfig.class})
class StatsServiceJpaTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final YearMonth DEC = YearMonth.of(2026, 12);
    private static final YearMonth NOV = YearMonth.of(2026, 11);

    static class MutableClock extends Clock {
        private volatile Instant instant = at(LocalDate.of(2026, 12, 28));

        void today(LocalDate date) {
            this.instant = at(date);
        }

        private static Instant at(LocalDate date) {
            return date.atTime(12, 0).atZone(SEOUL).toInstant();
        }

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
        MutableClock clock() {
            return new MutableClock();
        }
    }

    @Autowired
    private StatsService statsService;
    @Autowired
    private DefaultCategoryInitializer defaultCategoryInitializer;
    @Autowired
    private TransactionCategoryRepository categoryRepository;
    @Autowired
    private MutableClock clock;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Member member;
    private TransactionCategory food;
    private TransactionCategory cafe;
    private TransactionCategory shopping;
    private TransactionCategory salary;

    @BeforeEach
    void setUp() {
        clock.today(LocalDate.of(2026, 12, 28));
        defaultCategoryInitializer.run(null);
        member = persist(Member.create(Provider.KAKAO, "stats-test", "테스터", null));
        List<TransactionCategory> categories = categoryRepository.findAllUsableBy(member.getId());
        food = find(categories, TransactionType.EXPENSE, "식비");
        cafe = find(categories, TransactionType.EXPENSE, "카페");
        shopping = find(categories, TransactionType.EXPENSE, "쇼핑");
        salary = find(categories, TransactionType.INCOME, "월급");
    }

    // ---- 1. 월간 ----

    @Test
    void 이번_달_31일이면_30일까지인_지난달_전체와_비교한다() {
        clock.today(LocalDate.of(2026, 12, 31));
        expense(food, 10000, LocalDate.of(2026, 11, 1));
        expense(food, 5000, LocalDate.of(2026, 11, 30));
        expense(food, 12000, LocalDate.of(2026, 12, 31));

        assertThat(statsService.getMonthly(member.getId(), DEC).comparedToLastMonth()).isEqualTo(3000);
    }

    @Test
    void 이번_달이면_지난달_1일부터_오늘과_같은_날짜까지만_비교한다() {
        clock.today(LocalDate.of(2026, 11, 30));
        expense(food, 7000, LocalDate.of(2026, 10, 30));
        expense(food, 9000, LocalDate.of(2026, 10, 31)); // 오늘(30일) 이후라 빠진다
        expense(food, 10000, LocalDate.of(2026, 11, 2));

        assertThat(statsService.getMonthly(member.getId(), NOV).comparedToLastMonth()).isEqualTo(-3000);
    }

    @Test
    void 지난달이_2월이면_말일까지와_비교한다() {
        clock.today(LocalDate.of(2027, 3, 30));
        expense(food, 4000, LocalDate.of(2027, 2, 28));
        expense(food, 1000, LocalDate.of(2027, 3, 30));

        assertThat(statsService.getMonthly(member.getId(), YearMonth.of(2027, 3)).comparedToLastMonth())
                .isEqualTo(3000);

        clock.today(LocalDate.of(2027, 3, 15));
        expense(food, 2000, LocalDate.of(2027, 2, 10));
        // 2월 28일 4000 은 15일 이후라 빠지고, 3월은 30일 1000 까지 그 달 전체
        assertThat(statsService.getMonthly(member.getId(), YearMonth.of(2027, 3)).comparedToLastMonth())
                .isEqualTo(1000);
    }

    @Test
    void 지난_달은_그_전달_전체와_비교한다() {
        expense(food, 1000, LocalDate.of(2026, 10, 1));
        expense(food, 2000, LocalDate.of(2026, 10, 31));
        expense(food, 5000, LocalDate.of(2026, 11, 15));

        MonthlyStatsResponse response = statsService.getMonthly(member.getId(), NOV);

        assertThat(response.totalExpense()).isEqualTo(5000);
        assertThat(response.comparedToLastMonth()).isEqualTo(-2000);
    }

    @Test
    void 카테고리는_금액_큰_순이고_비율은_버리며_지출_없는_카테고리와_수입은_빠진다() {
        expense(food, 20000, LocalDate.of(2026, 12, 1));
        expense(cafe, 10000, LocalDate.of(2026, 12, 2));
        expense(shopping, 10000, LocalDate.of(2026, 12, 3));
        expense(shopping, 1, LocalDate.of(2026, 12, 3));
        income(salary, 300000, LocalDate.of(2026, 12, 5));

        MonthlyStatsResponse response = statsService.getMonthly(member.getId(), DEC);

        assertThat(response.totalExpense()).isEqualTo(40001);
        assertThat(response.categories()).extracting(MonthlyStatsResponse.CategoryAmount::name)
                .containsExactly("식비", "쇼핑", "카페");
        // 20000/40001 = 49.99..% → 49, 10001/40001 = 25.0..% → 25, 10000/40001 = 24.99..% → 24
        assertThat(response.categories()).extracting(MonthlyStatsResponse.CategoryAmount::ratio)
                .containsExactly(49, 25, 24);
    }

    @Test
    void 미래_달은_400() {
        assertThatThrownBy(() -> statsService.getMonthly(member.getId(), YearMonth.of(2027, 1)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(StatsErrorCode.FUTURE_MONTH_NOT_ALLOWED);
        assertThatThrownBy(() -> statsService.getShouldIBuy(member.getId(), YearMonth.of(2027, 1)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> statsService.getCategory(member.getId(), food.getId(), YearMonth.of(2027, 1)))
                .isInstanceOf(BusinessException.class);
    }

    // ---- 2. 살까말까 ----

    @Test
    void 참은_글의_아낀_금액은_살까말까는_가격_뭐살까는_최저가이고_산_글은_횟수만_센다() {
        ShouldIBuyPost buyOrNot = post(ShouldIBuyType.BUY_OR_NOT, "에어팟");
        ShouldIBuyProduct airpods = product(buyOrNot, "에어팟 프로", 359000, 0, List.of("https://img/airpods.png"));
        ShouldIBuyPost choice = post(ShouldIBuyType.CHOICE, "키보드 뭐 살까");
        product(choice, "비싼 키보드", 200000, 0, List.of("https://img/a.png"));
        product(choice, "싼 키보드", 80000, 1, List.of("https://img/b1.png", "https://img/b2.png"));
        ShouldIBuyPost bought = post(ShouldIBuyType.BUY_OR_NOT, "샀다");
        ShouldIBuyProduct boughtProduct = product(bought, null, 50000, 0, List.of());

        close(buyOrNot, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 10, 9, 0));
        close(choice, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 11, 9, 0));
        close(bought, ShouldIBuyDecision.BUY, boughtProduct, LocalDateTime.of(2026, 12, 12, 9, 0));

        ShouldIBuyStatsResponse response = statsService.getShouldIBuy(member.getId(), DEC);

        assertThat(response.savedAmount()).isEqualTo(439000);
        assertThat(response.notBoughtCount()).isEqualTo(2);
        assertThat(response.boughtCount()).isEqualTo(1);
        assertThat(response.items()).extracting(ShouldIBuyStatsResponse.Item::shouldIBuyId)
                .containsExactly(buyOrNot.getId(), choice.getId());
        ShouldIBuyStatsResponse.Item choiceItem = response.items().get(1);
        assertThat(choiceItem.savedAmount()).isEqualTo(80000);
        assertThat(choiceItem.productName()).isEqualTo("싼 키보드");
        assertThat(choiceItem.thumbnailUrl()).isEqualTo("https://img/b1.png");
        assertThat(choiceItem.decidedAt()).isEqualTo(LocalDateTime.of(2026, 12, 11, 9, 0));
        assertThat(response.items().get(0).productName()).isEqualTo(airpods.getName());
    }

    @Test
    void 목표가_없으면_아낀_일수는_null_있으면_하루_목표로_나눠_버린다() {
        ShouldIBuyPost post = post(ShouldIBuyType.BUY_OR_NOT, "에어팟");
        product(post, null, 100000, 0, List.of());
        close(post, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 10, 9, 0));

        ShouldIBuyStatsResponse noGoal = statsService.getShouldIBuy(member.getId(), DEC);
        assertThat(noGoal.savedDays()).isNull();
        assertThat(noGoal.items().get(0).productName()).isNull();
        assertThat(noGoal.items().get(0).thumbnailUrl()).isNull();

        MonthlySummary december = MonthlySummary.create(member, DEC);
        december.changeBudgetAmount(500000); // 하루 목표 16,129
        persist(december);

        assertThat(statsService.getShouldIBuy(member.getId(), DEC).savedDays()).isEqualTo(6); // 100000 / 16129 = 6.2
    }

    @Test
    void 결정한_시각으로_달을_나누고_결정_시각이_없으면_마감_시각으로_본다() {
        ShouldIBuyPost lastNight = post(ShouldIBuyType.BUY_OR_NOT, "11월 말 결정");
        product(lastNight, null, 1000, 0, List.of());
        close(lastNight, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 11, 30, 23, 59, 59));

        ShouldIBuyPost firstMorning = post(ShouldIBuyType.BUY_OR_NOT, "12월 1일 결정");
        product(firstMorning, null, 2000, 0, List.of());
        close(firstMorning, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 1, 0, 0));

        ShouldIBuyPost legacy = post(ShouldIBuyType.BUY_OR_NOT, "예전 글", LocalDateTime.of(2026, 11, 20, 12, 0));
        product(legacy, null, 4000, 0, List.of());
        close(legacy, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 3, 0, 0));
        em.flush();
        em.createNativeQuery("update should_i_buy_post set closed_at = null where id = " + legacy.getId())
                .executeUpdate();
        em.clear();

        ShouldIBuyPost open = post(ShouldIBuyType.BUY_OR_NOT, "아직 투표 중", LocalDateTime.of(2026, 12, 5, 12, 0));
        product(open, null, 8000, 0, List.of());

        assertThat(statsService.getShouldIBuy(member.getId(), NOV).items())
                .extracting(ShouldIBuyStatsResponse.Item::shouldIBuyId)
                .containsExactly(legacy.getId(), lastNight.getId());
        assertThat(statsService.getShouldIBuy(member.getId(), NOV).items().get(0).decidedAt())
                .isEqualTo(LocalDateTime.of(2026, 11, 20, 12, 0));
        assertThat(statsService.getShouldIBuy(member.getId(), DEC).savedAmount()).isEqualTo(2000);
    }

    @Test
    void 남의_살까말까는_포함하지_않는다() {
        Member other = persist(Member.create(Provider.KAKAO, "stats-other", "남", null));
        ShouldIBuyPost post = persist(ShouldIBuyPost.builder().author(other).type(ShouldIBuyType.BUY_OR_NOT)
                .title("남의 글").closesAt(LocalDateTime.of(2026, 12, 20, 12, 0)).build());
        product(post, null, 1000, 0, List.of());
        close(post, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 10, 9, 0));

        assertThat(statsService.getShouldIBuy(member.getId(), DEC).notBoughtCount()).isZero();
    }

    @Test
    void 살까말까_통계는_글_수와_관계없이_쿼리_수가_같다() {
        for (int i = 0; i < 2; i++) {
            decidedChoice(i);
        }
        em.flush();
        em.clear();
        long few = countQueries(() -> statsService.getShouldIBuy(member.getId(), DEC));

        for (int i = 2; i < 8; i++) {
            decidedChoice(i);
        }
        em.flush();
        em.clear();
        long many = countQueries(() -> statsService.getShouldIBuy(member.getId(), DEC));

        assertThat(many).isEqualTo(few);
    }

    // ---- 3. 카테고리 상세 ----

    @Test
    void 남의_카테고리는_404() {
        Member other = persist(Member.create(Provider.KAKAO, "stats-other", "남", null));
        TransactionCategory othersCategory = persist(
                TransactionCategory.createCustom(other, "데이트", "heart", TransactionType.EXPENSE, 99));

        assertThatThrownBy(() -> statsService.getCategory(member.getId(), othersCategory.getId(), DEC))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.CATEGORY_NOT_FOUND);
        assertThatThrownBy(() -> statsService.getCategory(member.getId(), Long.MAX_VALUE, DEC))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.CATEGORY_NOT_FOUND);
    }

    @Test
    void 카테고리_금액_비율_지난달_비교와_최근_6개월_평균() {
        clock.today(LocalDate.of(2026, 12, 15));
        expense(food, 30000, LocalDate.of(2026, 7, 1));   // 6개월 범위 밖
        expense(food, 10000, LocalDate.of(2026, 8, 31));
        expense(food, 20001, LocalDate.of(2026, 10, 10));
        expense(food, 6000, LocalDate.of(2026, 11, 15));
        expense(food, 9000, LocalDate.of(2026, 11, 16));  // 오늘(15일) 이후라 비교에서 빠진다
        expense(food, 5000, LocalDate.of(2026, 12, 3));
        expense(food, 4000, LocalDate.of(2026, 12, 3));
        expense(cafe, 6000, LocalDate.of(2026, 12, 4));
        income(salary, 100000, LocalDate.of(2026, 12, 5));

        CategoryStatsResponse response = statsService.getCategory(member.getId(), food.getId(), DEC);

        assertThat(response.amount()).isEqualTo(9000);
        assertThat(response.ratio()).isEqualTo(60); // 9000 / 15000
        assertThat(response.comparedToLastMonth()).isEqualTo(-3000); // 6000 - 9000
        assertThat(response.recentMonths()).extracting(CategoryStatsResponse.MonthAmount::yearMonth)
                .containsExactly(YearMonth.of(2026, 7), YearMonth.of(2026, 8), YearMonth.of(2026, 9),
                        YearMonth.of(2026, 10), NOV, DEC);
        assertThat(response.recentMonths()).extracting(CategoryStatsResponse.MonthAmount::amount)
                .containsExactly(30000L, 10000L, 0L, 20001L, 15000L, 9000L);
        assertThat(response.average()).isEqualTo(14000); // 84001 / 6 = 14000.1
    }

    @Test
    void 카테고리_내역은_최신_날짜순이고_같은_날은_최근_기록_순이다() {
        Transaction first = expense(food, 1000, LocalDate.of(2026, 12, 3));
        Transaction second = expense(food, 2000, LocalDate.of(2026, 12, 3));
        Transaction latestDate = expense(food, 3000, LocalDate.of(2026, 12, 10));
        expense(cafe, 4000, LocalDate.of(2026, 12, 10));
        expense(food, 5000, LocalDate.of(2026, 11, 30));

        CategoryStatsResponse response = statsService.getCategory(member.getId(), food.getId(), DEC);

        assertThat(response.transactions()).extracting(TransactionResponse::id)
                .containsExactly(latestDate.getId(), second.getId(), first.getId());
        assertThat(response.transactions().get(0).categoryName()).isEqualTo("식비");
    }

    @Test
    void 카테고리_상세는_내역_수와_관계없이_쿼리_수가_같다() {
        expense(food, 1000, LocalDate.of(2026, 12, 1));
        em.flush();
        em.clear();
        long few = countQueries(() -> statsService.getCategory(member.getId(), food.getId(), DEC));

        for (int day = 2; day <= 20; day++) {
            expense(food, 1000, LocalDate.of(2026, 12, day));
            expense(food, 1000, LocalDate.of(2026, 9, day));
        }
        em.flush();
        em.clear();
        long many = countQueries(() -> statsService.getCategory(member.getId(), food.getId(), DEC));

        assertThat(many).isEqualTo(few);
    }

    @Test
    void 월간_통계는_카테고리_수와_관계없이_쿼리_수가_같다() {
        expense(food, 1000, LocalDate.of(2026, 12, 1));
        em.flush();
        em.clear();
        long few = countQueries(() -> statsService.getMonthly(member.getId(), DEC));

        expense(cafe, 1000, LocalDate.of(2026, 12, 2));
        expense(shopping, 1000, LocalDate.of(2026, 12, 3));
        em.flush();
        em.clear();
        long many = countQueries(() -> statsService.getMonthly(member.getId(), DEC));

        assertThat(many).isEqualTo(few);
    }

    // ---- fixtures ----

    private Transaction expense(TransactionCategory category, int amount, LocalDate date) {
        return persist(Transaction.create(member, category, "내역", amount, date));
    }

    private void income(TransactionCategory category, int amount, LocalDate date) {
        persist(Transaction.create(member, category, "수입", amount, date));
    }

    private ShouldIBuyPost post(ShouldIBuyType type, String title) {
        return post(type, title, LocalDateTime.of(2026, 12, 20, 12, 0));
    }

    private ShouldIBuyPost post(ShouldIBuyType type, String title, LocalDateTime closesAt) {
        return persist(ShouldIBuyPost.builder().author(em.find(Member.class, member.getId())).type(type)
                .title(title).closesAt(closesAt).build());
    }

    private ShouldIBuyProduct product(ShouldIBuyPost post, String name, int price, int sortOrder,
                                      List<String> imageUrls) {
        return persist(ShouldIBuyProduct.create(em.find(ShouldIBuyPost.class, post.getId()), name, price, null,
                imageUrls, sortOrder));
    }

    private void close(ShouldIBuyPost post, ShouldIBuyDecision decision, ShouldIBuyProduct product,
                       LocalDateTime at) {
        ShouldIBuyPost managed = em.find(ShouldIBuyPost.class, post.getId());
        managed.close(decision, product == null ? null : em.find(ShouldIBuyProduct.class, product.getId()), null, at);
        em.flush();
    }

    private void decidedChoice(int i) {
        ShouldIBuyPost post = post(ShouldIBuyType.CHOICE, "글" + i);
        product(post, "A", 1000 + i, 0, List.of("https://img/" + i + "a.png"));
        product(post, "B", 2000 + i, 1, List.of("https://img/" + i + "b.png"));
        close(post, ShouldIBuyDecision.NOT_BUY, null, LocalDateTime.of(2026, 12, 10, 9, i));
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private TransactionCategory find(List<TransactionCategory> categories, TransactionType type, String name) {
        return categories.stream()
                .filter(c -> c.getType() == type && c.getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        em.clear();
        return statistics.getPrepareStatementCount();
    }
}
