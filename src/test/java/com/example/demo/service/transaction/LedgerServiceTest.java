package com.example.demo.service.transaction;

import static com.example.demo.service.transaction.LedgerFixtures.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.demo.dto.transaction.BudgetAmountResponse;
import com.example.demo.dto.transaction.BudgetResponse;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyLedgerResponse.Day;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse.CategoryExpense;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.CategoryExpenseSum;
import com.example.demo.repository.transaction.DailySummaryRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LedgerServiceTest {

    private static final long MEMBER_ID = 1L;
    private static final YearMonth DEC = YearMonth.of(2026, 12);
    // 2026-12-18 12:00 KST (UTC 기준으로는 아직 같은 날이지만, 월 경계 테스트는 아래에서 따로 확인)
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    @Mock
    private MonthlySummaryRepository monthlySummaryRepository;
    @Mock
    private DailySummaryRepository dailySummaryRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private SummaryService summaryService;

    private LedgerService ledgerService;
    private final Member me = member(MEMBER_ID);

    @BeforeEach
    void setUp() {
        ledgerService = new LedgerService(monthlySummaryRepository, dailySummaryRepository, transactionRepository,
                memberRepository, summaryService, CLOCK);
        given(memberRepository.getReferenceById(MEMBER_ID)).willReturn(me);
        given(dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(any(), any(), any()))
                .willReturn(List.of());
    }

    @Test
    void 월별_조회는_하루_목표를_소수점_버림으로_계산하고_날짜별_달성_여부를_준다() {
        givenMonthly(DEC, 500_000, 40_000, 750_000);
        given(dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(
                MEMBER_ID, DEC.atDay(1), DEC.atEndOfMonth())).willReturn(List.of(
                daily(DEC.atDay(1), 16_129, 0),      // 하루 목표와 같으면 달성
                daily(DEC.atDay(2), 16_130, 0),      // 1원 초과
                daily(DEC.atDay(3), 0, 750_000),     // 수입만 있는 날
                daily(DEC.atDay(4), 0, 0)            // 내역을 모두 지운 날 → 제외
        ));

        MonthlyLedgerResponse response = ledgerService.getMonthly(MEMBER_ID, DEC);

        assertThat(response.budgetAmount()).isEqualTo(500_000);
        assertThat(response.dailyGoal()).isEqualTo(16_129);   // 500,000 ÷ 31 = 16,129.03
        assertThat(response.remainingBudget()).isEqualTo(460_000);
        assertThat(response.totalExpense()).isEqualTo(40_000);
        assertThat(response.totalIncome()).isEqualTo(750_000);
        assertThat(response.days()).extracting(Day::date)
                .containsExactly(DEC.atDay(1), DEC.atDay(2), DEC.atDay(3));
        assertThat(response.days()).extracting(Day::goalAchieved).containsExactly(true, false, true);
    }

    @Test
    void 목표가_없으면_하루_목표와_달성_여부는_null() {
        givenMonthly(DEC, null, 10_000, 0);
        given(dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(any(), any(), any()))
                .willReturn(List.of(daily(DEC.atDay(1), 10_000, 0)));

        MonthlyLedgerResponse response = ledgerService.getMonthly(MEMBER_ID, DEC);

        assertThat(response.budgetAmount()).isNull();
        assertThat(response.dailyGoal()).isNull();
        assertThat(response.remainingBudget()).isNull();
        assertThat(response.days().get(0).goalAchieved()).isNull();
    }

    @Test
    void 기록이_없는_달은_저장하지_않고_직전_달_목표를_이어받아_보여준다() {
        YearMonth jan = YearMonth.of(2027, 1);
        MonthlySummary november = monthly(YearMonth.of(2026, 11), 310_000, 0, 0);
        given(monthlySummaryRepository.findByMemberIdAndMonth(MEMBER_ID, jan.atDay(1))).willReturn(Optional.empty());
        given(monthlySummaryRepository.findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(MEMBER_ID, jan.atDay(1)))
                .willReturn(Optional.of(november));

        MonthlyLedgerResponse response = ledgerService.getMonthly(MEMBER_ID, jan);

        assertThat(response.budgetAmount()).isEqualTo(310_000);
        assertThat(response.dailyGoal()).isEqualTo(10_000);
        assertThat(response.totalExpense()).isZero();
        verify(monthlySummaryRepository, never()).save(any());
    }

    @Test
    void 목표_조회는_그_달_목표를_준다() {
        givenMonthly(YearMonth.of(2026, 11), 310_000, 0, 0);   // 지난 달도 조회할 수 있다

        BudgetAmountResponse response = ledgerService.getBudget(MEMBER_ID, YearMonth.of(2026, 11));

        assertThat(response.yearMonth()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(response.budgetAmount()).isEqualTo(310_000);
        verify(monthlySummaryRepository, never()).findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(any(), any());
    }

    @Test
    void 목표_조회는_그_달_행이_없으면_저장하지_않고_직전_달_목표를_이어받는다() {
        YearMonth feb = YearMonth.of(2027, 2);
        given(monthlySummaryRepository.findByMemberIdAndMonth(MEMBER_ID, feb.atDay(1))).willReturn(Optional.empty());
        given(monthlySummaryRepository.findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(MEMBER_ID, feb.atDay(1)))
                .willReturn(Optional.of(monthly(DEC, 450_000, 0, 0)));

        BudgetAmountResponse response = ledgerService.getBudget(MEMBER_ID, feb);

        assertThat(response.yearMonth()).isEqualTo(feb);
        assertThat(response.budgetAmount()).isEqualTo(450_000);
        verify(monthlySummaryRepository, never()).save(any());
        verify(summaryService, never()).ensureMonthly(any(), any());
    }

    @Test
    void 목표를_정한_적이_없으면_목표_조회의_budgetAmount는_null() {
        given(monthlySummaryRepository.findByMemberIdAndMonth(MEMBER_ID, DEC.atDay(1))).willReturn(Optional.empty());
        given(monthlySummaryRepository.findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(MEMBER_ID, DEC.atDay(1)))
                .willReturn(Optional.empty());

        BudgetAmountResponse response = ledgerService.getBudget(MEMBER_ID, DEC);

        assertThat(response.yearMonth()).isEqualTo(DEC);
        assertThat(response.budgetAmount()).isNull();
        verify(monthlySummaryRepository, never()).save(any());
    }

    @Test
    void 이번_달_목표를_설정하면_하루_목표가_다시_계산된다() {
        MonthlySummary december = givenMonthly(DEC, 450_000, 100_000, 0);

        BudgetResponse response = ledgerService.updateBudget(MEMBER_ID, DEC, 620_000);

        verify(summaryService).ensureMonthly(MEMBER_ID, DEC);
        assertThat(december.getBudgetAmount()).isEqualTo(620_000);
        assertThat(response.dailyGoal()).isEqualTo(20_000);
        assertThat(response.remainingBudget()).isEqualTo(520_000);
    }

    @Test
    void 미래_달_목표도_설정할_수_있다() {
        YearMonth feb = YearMonth.of(2027, 2);
        givenMonthly(feb, null, 0, 0);

        BudgetResponse response = ledgerService.updateBudget(MEMBER_ID, feb, 280_000);

        assertThat(response.dailyGoal()).isEqualTo(10_000);
    }

    @Test
    void 지난_달_목표는_변경할_수_없다() {
        assertThatThrownBy(() -> ledgerService.updateBudget(MEMBER_ID, YearMonth.of(2026, 11), 100_000))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TransactionErrorCode.PAST_MONTH_BUDGET_NOT_MODIFIABLE);
        verify(summaryService, never()).ensureMonthly(any(), any());
    }

    @Test
    void 한국_시간_기준으로_이번_달을_판단한다() {
        // UTC 로는 11월 30일 15:00 이지만 한국은 12월 1일 00:00 → 11월은 지난 달
        LedgerService atMonthStart = new LedgerService(monthlySummaryRepository, dailySummaryRepository,
                transactionRepository, memberRepository, summaryService,
                Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"), ZoneId.of("Asia/Seoul")));

        assertThatThrownBy(() -> atMonthStart.updateBudget(MEMBER_ID, YearMonth.of(2026, 11), 100_000))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 월말결산은_목표_대비와_달성_일수와_카테고리_상위_5개를_준다() {
        givenMonthly(DEC, 310_000, 200_000, 50_000);   // 하루 목표 10,000
        // 오늘(18일)까지 18일 중 2일 초과, 나머지(기록 없는 날 포함)는 달성
        given(dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(
                MEMBER_ID, DEC.atDay(1), DEC.atEndOfMonth())).willReturn(List.of(
                daily(DEC.atDay(1), 150_000, 0),
                daily(DEC.atDay(2), 10_000, 0),
                daily(DEC.atDay(3), 10_001, 0),
                daily(DEC.atDay(25), 29_999, 0)));  // 오늘 이후 → 결산 대상 아님
        given(transactionRepository.sumExpenseByCategory(MEMBER_ID, DEC.atDay(1), DEC.atEndOfMonth()))
                .willReturn(List.of(
                        new CategoryExpenseSum(1L, "식비", "food", 100_000L),
                        new CategoryExpenseSum(2L, "카페", "cafe", 50_000L),
                        new CategoryExpenseSum(3L, "쇼핑", "shopping", 20_000L),
                        new CategoryExpenseSum(4L, "교통", "transport", 15_000L),
                        new CategoryExpenseSum(5L, "생활", "living", 10_000L),
                        new CategoryExpenseSum(6L, "문화", "culture", 5_000L)));

        MonthlyRecapResponse recap = ledgerService.getMonthlyRecap(MEMBER_ID, DEC);

        assertThat(recap.totalExpense()).isEqualTo(200_000);
        assertThat(recap.totalIncome()).isEqualTo(50_000);
        assertThat(recap.budgetDifference()).isEqualTo(110_000);
        assertThat(recap.budgetUsageRate()).isEqualTo(64);     // 200,000 / 310,000 = 64.5%
        assertThat(recap.elapsedDays()).isEqualTo(18);
        assertThat(recap.achievedDays()).isEqualTo(16);
        assertThat(recap.topCategories()).extracting(CategoryExpense::categoryName)
                .containsExactly("식비", "카페", "쇼핑", "교통", "생활");
        assertThat(recap.topCategories()).extracting(CategoryExpense::ratio).containsExactly(50, 25, 10, 7, 5);
    }

    @Test
    void 지난_달_결산은_그_달_전체가_대상이고_목표가_없으면_달성_일수와_사용률은_null() {
        YearMonth nov = YearMonth.of(2026, 11);
        givenMonthly(nov, null, 0, 0);
        given(transactionRepository.sumExpenseByCategory(any(), any(), any())).willReturn(List.of());

        MonthlyRecapResponse recap = ledgerService.getMonthlyRecap(MEMBER_ID, nov);

        assertThat(recap.elapsedDays()).isEqualTo(30);
        assertThat(recap.achievedDays()).isNull();
        assertThat(recap.budgetUsageRate()).isNull();
        assertThat(recap.topCategories()).isEmpty();
    }

    @Test
    void 목표가_0원이면_사용률은_null이고_지출이_없는_날만_달성() {
        givenMonthly(DEC, 0, 3_000, 0);
        given(dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(any(), any(), any()))
                .willReturn(List.of(daily(DEC.atDay(5), 3_000, 0)));
        given(transactionRepository.sumExpenseByCategory(any(), any(), any())).willReturn(List.of());

        MonthlyRecapResponse recap = ledgerService.getMonthlyRecap(MEMBER_ID, DEC);

        assertThat(recap.budgetUsageRate()).isNull();
        assertThat(recap.achievedDays()).isEqualTo(17);
    }

    private MonthlySummary givenMonthly(YearMonth yearMonth, Integer budget, long expense, long income) {
        MonthlySummary summary = monthly(yearMonth, budget, expense, income);
        given(monthlySummaryRepository.findByMemberIdAndMonth(MEMBER_ID, yearMonth.atDay(1)))
                .willReturn(Optional.of(summary));
        return summary;
    }

    private MonthlySummary monthly(YearMonth yearMonth, Integer budget, long expense, long income) {
        MonthlySummary summary = MonthlySummary.create(me, yearMonth);
        if (budget != null) {
            summary.changeBudgetAmount(budget);
        }
        ReflectionTestUtils.setField(summary, "totalExpense", expense);
        ReflectionTestUtils.setField(summary, "totalIncome", income);
        return summary;
    }

    private DailySummary daily(LocalDate date, long expense, long income) {
        DailySummary daily = DailySummary.create(me, date);
        ReflectionTestUtils.setField(daily, "expense", expense);
        ReflectionTestUtils.setField(daily, "income", income);
        return daily;
    }
}
