package com.example.demo.service.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.example.demo.dto.transaction.CategoryCreateRequest;
import com.example.demo.dto.transaction.CategoryListResponse;
import com.example.demo.dto.transaction.CategoryResponse;
import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteResponse;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.dto.transaction.RecentTransactionResponse;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.DailySummaryRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.service.group.ChatMessageService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 DB(H2)에서 내역 등록 / 수정 / 삭제 시 DailySummary · MonthlySummary 합계가 맞게 갱신되는지 검증한다.
 * 요약 행 생성은 REQUIRES_NEW 라 테스트 트랜잭션 안에서는 회원 행이 보이지 않으므로, 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({TransactionService.class, CategoryService.class, SummaryService.class, SummaryRowCreator.class,
        LedgerService.class, FavoriteService.class,
        DefaultCategoryInitializer.class, JpaAuditingConfig.class, LedgerSummaryJpaTest.FixedClockConfig.class})
class LedgerSummaryJpaTest {

    private static final LocalDate DEC_18 = LocalDate.of(2026, 12, 18);
    private static final LocalDate DEC_19 = LocalDate.of(2026, 12, 19);
    private static final LocalDate JAN_02 = LocalDate.of(2027, 1, 2);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    /** 공유 그룹 변경은 TransactionShareEditJpaTest 에서 검증한다 (여기서는 groupIds 를 보내지 않음). */
    @MockitoBean
    private ChatMessageService chatMessageService;
    @Autowired
    private TransactionService transactionService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private LedgerService ledgerService;
    @Autowired
    private FavoriteService favoriteService;
    @Autowired
    private DefaultCategoryInitializer defaultCategoryInitializer;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private DailySummaryRepository dailySummaryRepository;
    @Autowired
    private MonthlySummaryRepository monthlySummaryRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long memberId;
    private Long foodId;
    private Long cafeId;
    private Long salaryId;
    private Long expenseFallbackId;

    @BeforeEach
    void setUp() {
        defaultCategoryInitializer.run(null);
        memberId = memberRepository.save(Member.create(Provider.KAKAO, "ledger-test", "테스터", null)).getId();

        CategoryListResponse categories = categoryService.getCategories(memberId);
        foodId = idOf(categories.expense(), "식비");
        cafeId = idOf(categories.expense(), "카페");
        salaryId = idOf(categories.income(), "월급");
        expenseFallbackId = idOf(categories.expense(), "기타");
    }

    @AfterEach
    void tearDown() {
        // soft delete 된 행까지 지우기 위해 JPQL(@SQLRestriction 적용) 대신 SQL 로 정리
        for (String table : List.of("favorite_transaction", "transactions", "daily_summary", "monthly_summary",
                "transaction_category", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 기본_카테고리는_지출_8개_수입_5개이고_기타가_마지막이다() {
        CategoryListResponse categories = categoryService.getCategories(memberId);

        assertThat(categories.expense()).extracting(CategoryResponse::name)
                .containsExactly("식비", "카페", "쇼핑", "교통", "생활", "문화", "건강", "기타");
        assertThat(categories.income()).extracting(CategoryResponse::name)
                .containsExactly("월급", "용돈", "부수입", "환급", "기타");
        assertThat(categories.expense()).extracting(CategoryResponse::iconKey)
                .containsExactly("food", "cafe", "shopping", "transport", "living", "culture", "health", "etc");

        defaultCategoryInitializer.run(null);
        assertThat(categoryService.getCategories(memberId).expense()).hasSize(8);
    }

    @Test
    void 등록하면_일별_월별_합계에_지출과_수입이_따로_더해진다() {
        create(TransactionType.EXPENSE, foodId, 5500, DEC_18);
        create(TransactionType.EXPENSE, cafeId, 4500, DEC_18);
        create(TransactionType.INCOME, salaryId, 300000, DEC_18);
        create(TransactionType.EXPENSE, foodId, 10000, DEC_19);

        assertDaily(DEC_18, 10000, 300000);
        assertDaily(DEC_19, 10000, 0);
        assertMonthly(YearMonth.of(2026, 12), 20000, 300000);

        MonthlyTransactionsResponse monthly = transactionService.getMonthly(memberId, YearMonth.of(2026, 12));
        assertThat(monthly.totalExpense()).isEqualTo(20000);
        assertThat(monthly.totalIncome()).isEqualTo(300000);
        assertThat(monthly.transactions()).hasSize(4);
    }

    @Test
    void 다른_달로_수정하면_이전_달에서_빠지고_새_달에_더해지며_새_달은_직전_목표를_이어받는다() {
        TransactionResponse created = create(TransactionType.EXPENSE, foodId, 5000, DEC_18);
        create(TransactionType.EXPENSE, foodId, 1000, DEC_18);
        MonthlySummary december = monthlySummaryRepository.findByMemberIdAndMonth(memberId, DEC_18.withDayOfMonth(1))
                .orElseThrow();
        december.changeBudgetAmount(450000);
        monthlySummaryRepository.save(december);

        transactionService.update(memberId, created.id(),
                new TransactionUpdateRequest(TransactionType.EXPENSE, cafeId, "옮김", 7000, JAN_02, null));

        assertDaily(DEC_18, 1000, 0);
        assertMonthly(YearMonth.of(2026, 12), 1000, 0);
        assertDaily(JAN_02, 7000, 0);
        assertMonthly(YearMonth.of(2027, 1), 7000, 0);
        assertThat(monthly(YearMonth.of(2027, 1)).getBudgetAmount()).isEqualTo(450000);
    }

    @Test
    void 지출을_수입으로_수정하면_지출에서_빠지고_수입에_더해진다() {
        TransactionResponse created = create(TransactionType.EXPENSE, foodId, 5000, DEC_18);

        transactionService.update(memberId, created.id(),
                new TransactionUpdateRequest(TransactionType.INCOME, salaryId, "환불", 5000, DEC_18, null));

        assertDaily(DEC_18, 0, 5000);
        assertMonthly(YearMonth.of(2026, 12), 0, 5000);
    }

    @Test
    void 삭제하면_합계에서_빠지고_조회되지_않는다() {
        TransactionResponse created = create(TransactionType.EXPENSE, foodId, 5000, DEC_18);
        create(TransactionType.EXPENSE, foodId, 3000, DEC_18);

        transactionService.delete(memberId, created.id());

        assertDaily(DEC_18, 3000, 0);
        assertMonthly(YearMonth.of(2026, 12), 3000, 0);
        assertThat(transactionService.getMonthly(memberId, YearMonth.of(2026, 12)).transactions())
                .extracting(TransactionResponse::amount).containsExactly(3000);
    }

    @Test
    void 카테고리를_삭제하면_내역이_같은_타입의_기타로_옮겨지고_합계는_그대로다() {
        CategoryResponse custom = categoryService.create(memberId,
                new CategoryCreateRequest(TransactionType.EXPENSE, "데이트", "heart"));
        create(TransactionType.EXPENSE, custom.id(), 20000, DEC_18);

        categoryService.delete(memberId, custom.id());

        assertThat(transactionService.getMonthly(memberId, YearMonth.of(2026, 12)).transactions())
                .extracting(TransactionResponse::categoryId).containsExactly(expenseFallbackId);
        assertThat(categoryService.getCategories(memberId).expense())
                .extracting(CategoryResponse::name).doesNotContain("데이트");
        assertDaily(DEC_18, 20000, 0);
    }

    @Test
    void 같은_날_첫_기록이_동시에_들어와도_요약_행은_하나이고_합계가_맞다() throws Exception {
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                start.await();
                return create(TransactionType.EXPENSE, foodId, 1000, DEC_18);
            }));
        }
        start.countDown();
        for (Future<?> future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }
        executor.shutdown();

        assertDaily(DEC_18, threads * 1000L, 0);
        assertMonthly(YearMonth.of(2026, 12), threads * 1000L, 0);
        assertThat(dailySummaryRepository.count()).isEqualTo(1);
        assertThat(monthlySummaryRepository.count()).isEqualTo(1);
    }

    @Test
    void 목표를_설정하면_월별_조회에_하루_목표와_달성_여부가_반영된다() {
        create(TransactionType.EXPENSE, foodId, 10_000, DEC_18);
        create(TransactionType.EXPENSE, cafeId, 20_001, DEC_19);

        ledgerService.updateBudget(memberId, YearMonth.of(2026, 12), 620_000);   // 하루 목표 20,000
        MonthlyLedgerResponse monthly = ledgerService.getMonthly(memberId, YearMonth.of(2026, 12));

        assertThat(monthly.budgetAmount()).isEqualTo(620_000);
        assertThat(monthly.dailyGoal()).isEqualTo(20_000);
        assertThat(monthly.remainingBudget()).isEqualTo(620_000 - 30_001);
        assertThat(monthly.days()).extracting(MonthlyLedgerResponse.Day::goalAchieved).containsExactly(true, false);

        // 기록 없는 1월은 12월 목표를 이어받아 보여준다
        assertThat(ledgerService.getMonthly(memberId, YearMonth.of(2027, 1)).budgetAmount()).isEqualTo(620_000);
    }

    @Test
    void 목표_조회는_요약_행을_새로_만들지_않는다() {
        // 목표를 정한 적이 없으면 null, 행도 생기지 않는다
        assertThat(ledgerService.getBudget(memberId, YearMonth.of(2026, 12)).budgetAmount()).isNull();
        assertThat(monthlySummaryRepository.count()).isZero();

        ledgerService.updateBudget(memberId, YearMonth.of(2026, 12), 450_000);

        assertThat(ledgerService.getBudget(memberId, YearMonth.of(2026, 12)).budgetAmount()).isEqualTo(450_000);
        // 이후 달은 12월 목표를 이어받고, 이전 달은 이어받을 목표가 없어 null
        assertThat(ledgerService.getBudget(memberId, YearMonth.of(2027, 3)).budgetAmount()).isEqualTo(450_000);
        assertThat(ledgerService.getBudget(memberId, YearMonth.of(2026, 11)).budgetAmount()).isNull();
        assertThat(monthlySummaryRepository.count()).isEqualTo(1);
    }

    @Test
    void 기록_전에_목표부터_설정해도_이후_기록이_같은_행에_더해진다() {
        ledgerService.updateBudget(memberId, YearMonth.of(2026, 12), 310_000);
        create(TransactionType.EXPENSE, foodId, 5_000, DEC_18);

        assertMonthly(YearMonth.of(2026, 12), 5_000, 0);
        assertThat(monthly(YearMonth.of(2026, 12)).getBudgetAmount()).isEqualTo(310_000);
        assertThat(monthlySummaryRepository.count()).isEqualTo(1);
    }

    @Test
    void 월말결산의_카테고리별_합계는_지출만_금액_큰_순으로_집계한다() {
        create(TransactionType.EXPENSE, foodId, 6_000, DEC_18);
        create(TransactionType.EXPENSE, foodId, 4_000, DEC_19);
        create(TransactionType.EXPENSE, cafeId, 30_000, DEC_18);
        create(TransactionType.INCOME, salaryId, 1_000_000, DEC_18);
        create(TransactionType.EXPENSE, foodId, 99_000, JAN_02);   // 다른 달
        TransactionResponse deleted = create(TransactionType.EXPENSE, cafeId, 50_000, DEC_18);
        transactionService.delete(memberId, deleted.id());

        MonthlyRecapResponse recap = ledgerService.getMonthlyRecap(memberId, YearMonth.of(2026, 12));

        assertThat(recap.totalExpense()).isEqualTo(40_000);
        assertThat(recap.topCategories()).extracting(MonthlyRecapResponse.CategoryExpense::categoryName)
                .containsExactly("카페", "식비");
        assertThat(recap.topCategories()).extracting(MonthlyRecapResponse.CategoryExpense::amount)
                .containsExactly(30_000L, 10_000L);
        assertThat(recap.topCategories()).extracting(MonthlyRecapResponse.CategoryExpense::ratio)
                .containsExactly(75, 25);
    }

    @Test
    void 즐겨찾기로_기록하면_오늘_날짜로_등록되고_합계에_더해진다() {
        TransactionResponse original = create(TransactionType.EXPENSE, foodId, 5_500, DEC_19);
        FavoriteResponse favorite = favoriteService.add(memberId, new FavoriteCreateRequest(original.id(), null, null, null));

        TransactionResponse recorded = favoriteService.record(memberId, favorite.id());

        assertThat(recorded.date()).isEqualTo(DEC_18);   // 고정 Clock 기준 오늘
        assertThat(recorded.categoryId()).isEqualTo(foodId);
        assertDaily(DEC_18, 5_500, 0);
        assertMonthly(YearMonth.of(2026, 12), 11_000, 0);
    }

    @Test
    void 즐겨찾기는_14개까지만_추가할_수_있다() {
        for (int i = 0; i < FavoriteTransaction.MAX_COUNT; i++) {
            favoriteService.add(memberId, new FavoriteCreateRequest(null, foodId, "학식" + i, 5_500));
        }

        assertThatThrownBy(() -> favoriteService.add(memberId, new FavoriteCreateRequest(null, foodId, "초과", 1_000)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.FAVORITE_LIMIT_EXCEEDED);
        assertThat(favoriteService.getFavorites(memberId).favorites()).extracting(FavoriteResponse::content)
                .startsWith("학식0", "학식1").hasSize(14);
    }

    @Test
    void 즐겨찾기를_수정하면_DB에_반영되고_순서는_그대로다() {
        FavoriteResponse first = favoriteService.add(memberId, new FavoriteCreateRequest(null, foodId, "학식", 5500));
        favoriteService.add(memberId, new FavoriteCreateRequest(null, foodId, "편의점", 3000));

        FavoriteResponse updated = favoriteService.update(memberId, first.id(),
                new FavoriteCreateRequest(null, cafeId, "아아", 4500));

        assertThat(updated.categoryName()).isEqualTo("카페");
        assertThat(favoriteService.getFavorites(memberId).favorites())
                .extracting(FavoriteResponse::id, FavoriteResponse::categoryId, FavoriteResponse::content,
                        FavoriteResponse::amount)
                .first().isEqualTo(tuple(first.id(), cafeId, "아아", 4500));
    }

    @Test
    void 카테고리를_삭제하면_즐겨찾기도_기타로_옮겨진다() {
        CategoryResponse custom = categoryService.create(memberId,
                new CategoryCreateRequest(TransactionType.EXPENSE, "데이트", "heart"));
        favoriteService.add(memberId, new FavoriteCreateRequest(null, custom.id(), "영화", 15_000));

        categoryService.delete(memberId, custom.id());

        assertThat(favoriteService.getFavorites(memberId).favorites())
                .extracting(FavoriteResponse::categoryId).containsExactly(expenseFallbackId);
    }

    @Test
    void 이전_소비내역은_내용과_금액이_같으면_합치고_마지막으로_쓴_순서로_준다() {
        record(foodId, "학식", 5500, DEC_18);
        TransactionResponse snack = record(foodId, "김밥", 3000, DEC_18);
        TransactionResponse lunchAgain = record(foodId, "학식", 5500, DEC_19);
        TransactionResponse lunchPricier = record(foodId, "학식", 6000, DEC_18);
        TransactionResponse convenience = record(foodId, "편의점", 2000, LocalDate.of(2026, 12, 1));
        record(cafeId, "아아", 4500, JAN_02);
        TransactionResponse deleted = record(foodId, "삭제됨", 1000, JAN_02);
        transactionService.delete(memberId, deleted.id());

        List<RecentTransactionResponse> recent = transactionService.getRecent(memberId, foodId, 14);

        // 같은 날짜(12/18)면 나중에 등록한 것이 먼저. id 는 그 (내용, 금액) 중 마지막으로 등록한 내역의 것
        assertThat(recent).containsExactly(
                new RecentTransactionResponse(lunchAgain.id(), "학식", 5500, DEC_19),
                new RecentTransactionResponse(lunchPricier.id(), "학식", 6000, DEC_18),
                new RecentTransactionResponse(snack.id(), "김밥", 3000, DEC_18),
                new RecentTransactionResponse(convenience.id(), "편의점", 2000, LocalDate.of(2026, 12, 1)));
        assertThat(transactionService.getRecent(memberId, foodId, 2)).extracting(RecentTransactionResponse::amount)
                .containsExactly(5500, 6000);
    }

    @Test
    void 이전_소비내역은_최대_14개이고_limit_은_1에서_14_사이다() {
        TransactionResponse first = record(foodId, "내역0", 1000, DEC_18);
        for (int i = 1; i < 16; i++) {
            record(foodId, "내역" + i, 1000 + i, DEC_18.minusDays(i));
        }

        assertThat(transactionService.getRecent(memberId, foodId, TransactionService.MAX_RECENT_LIMIT))
                .hasSize(14)
                .first().isEqualTo(new RecentTransactionResponse(first.id(), "내역0", 1000, DEC_18));
        for (int invalid : new int[]{0, 15}) {
            assertThatThrownBy(() -> transactionService.getRecent(memberId, foodId, invalid))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(CommonErrorCode.INVALID_INPUT_VALUE);
        }
    }

    @Test
    void 이전_소비내역은_내_내역만_보이고_남의_카테고리는_403_없는_카테고리는_404() {
        Long otherId = memberRepository.save(Member.create(Provider.KAKAO, "ledger-other", "남", null)).getId();
        transactionService.create(otherId, new TransactionRequest(TransactionType.EXPENSE, foodId, "남의 학식", 7000,
                DEC_18));
        CategoryResponse othersCustom = categoryService.create(otherId,
                new CategoryCreateRequest(TransactionType.EXPENSE, "남의 것", "heart"));
        record(foodId, "학식", 5500, DEC_18);

        assertThat(transactionService.getRecent(memberId, foodId, 14)).extracting(RecentTransactionResponse::content)
                .containsExactly("학식");
        assertThat(transactionService.getRecent(memberId, cafeId, 14)).isEmpty();
        assertThatThrownBy(() -> transactionService.getRecent(memberId, othersCustom.id(), 14))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.CATEGORY_ACCESS_DENIED);
        assertThatThrownBy(() -> transactionService.getRecent(memberId, 999_999L, 14))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.CATEGORY_NOT_FOUND);
    }

    private TransactionResponse record(Long categoryId, String content, int amount, LocalDate date) {
        return transactionService.create(memberId,
                new TransactionRequest(TransactionType.EXPENSE, categoryId, content, amount, date));
    }

    private TransactionResponse create(TransactionType type, Long categoryId, int amount, LocalDate date) {
        return transactionService.create(memberId, new TransactionRequest(type, categoryId, "내역", amount, date));
    }

    private void assertDaily(LocalDate date, long expense, long income) {
        DailySummary daily = dailySummaryRepository.findByMemberIdAndDate(memberId, date).orElseThrow();
        assertThat(daily.getExpense()).as("daily expense %s", date).isEqualTo(expense);
        assertThat(daily.getIncome()).as("daily income %s", date).isEqualTo(income);
    }

    private void assertMonthly(YearMonth yearMonth, long expense, long income) {
        MonthlySummary monthly = monthly(yearMonth);
        assertThat(monthly.getTotalExpense()).as("monthly expense %s", yearMonth).isEqualTo(expense);
        assertThat(monthly.getTotalIncome()).as("monthly income %s", yearMonth).isEqualTo(income);
    }

    private MonthlySummary monthly(YearMonth yearMonth) {
        return monthlySummaryRepository.findByMemberIdAndMonth(memberId, yearMonth.atDay(1)).orElseThrow();
    }

    private Long idOf(List<CategoryResponse> categories, String name) {
        return categories.stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow().id();
    }
}
