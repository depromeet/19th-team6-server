package com.example.demo.service.transaction;

import com.example.demo.dto.transaction.BudgetAmountResponse;
import com.example.demo.dto.transaction.BudgetResponse;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse.CategoryExpense;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.DailySummaryRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 가계부 홈(월 요약 + 달력), 이달 목표, 월말결산.
 * 하루 목표 · 달성 여부는 저장하지 않고 MonthlySummary 의 계산 메서드로 구한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LedgerService {

    static final int TOP_CATEGORY_LIMIT = 5;

    private final MonthlySummaryRepository monthlySummaryRepository;
    private final DailySummaryRepository dailySummaryRepository;
    private final TransactionRepository transactionRepository;
    private final MemberRepository memberRepository;
    private final SummaryService summaryService;
    private final Clock clock;

    public MonthlyLedgerResponse getMonthly(Long memberId, YearMonth yearMonth) {
        MonthlySummary monthly = findOrPreview(memberId, yearMonth);
        List<MonthlyLedgerResponse.Day> days = findDailies(memberId, yearMonth).stream()
                // 내역을 모두 지워 0원이 된 날은 기록 없는 날과 같게 내려준다
                .filter(daily -> daily.getExpense() != 0 || daily.getIncome() != 0)
                .map(daily -> new MonthlyLedgerResponse.Day(daily.getDate(), daily.getExpense(), daily.getIncome(),
                        monthly.isGoalAchieved(daily.getExpense())))
                .toList();

        return new MonthlyLedgerResponse(yearMonth, monthly.getBudgetAmount(), monthly.getDailyGoal(),
                monthly.getRemainingBudget(), monthly.getTotalExpense(), monthly.getTotalIncome(), days);
    }

    /** 지난 달 · 이번 달 · 미래 달 모두 조회할 수 있다. 요약 행이 없어도 새로 저장하지 않는다. */
    public BudgetAmountResponse getBudget(Long memberId, YearMonth yearMonth) {
        return new BudgetAmountResponse(yearMonth, findOrPreview(memberId, yearMonth).getBudgetAmount());
    }

    /** 이번 달 · 미래 달만 설정할 수 있다. 하루 목표 · 달성 여부는 계산값이라 그 달 지난 날짜까지 바로 반영된다. */
    @Transactional
    public BudgetResponse updateBudget(Long memberId, YearMonth yearMonth, int budgetAmount) {
        if (yearMonth.isBefore(YearMonth.now(clock))) {
            throw new BusinessException(TransactionErrorCode.PAST_MONTH_BUDGET_NOT_MODIFIABLE);
        }
        summaryService.ensureMonthly(memberId, yearMonth);
        MonthlySummary monthly = monthlySummaryRepository.findByMemberIdAndMonth(memberId, yearMonth.atDay(1))
                .orElseThrow(() -> new IllegalStateException("MonthlySummary 생성 실패: " + yearMonth));
        monthly.changeBudgetAmount(budgetAmount);
        return new BudgetResponse(yearMonth, monthly.getBudgetAmount(), monthly.getDailyGoal(),
                monthly.getRemainingBudget());
    }

    public MonthlyRecapResponse getMonthlyRecap(Long memberId, YearMonth yearMonth) {
        MonthlySummary monthly = findOrPreview(memberId, yearMonth);
        long totalExpense = monthly.getTotalExpense();

        List<CategoryExpense> topCategories = transactionRepository
                .sumExpenseByCategory(memberId, yearMonth.atDay(1), yearMonth.atEndOfMonth()).stream()
                .limit(TOP_CATEGORY_LIMIT)
                .map(sum -> new CategoryExpense(sum.categoryId(), sum.categoryName(), sum.categoryIconKey(),
                        sum.amount(), ratio(sum.amount(), totalExpense)))
                .toList();

        int elapsedDays = elapsedDays(yearMonth);
        return new MonthlyRecapResponse(
                yearMonth,
                totalExpense,
                monthly.getTotalIncome(),
                monthly.getBudgetAmount(),
                monthly.getRemainingBudget(),
                budgetUsageRate(monthly),
                elapsedDays,
                countAchievedDays(memberId, monthly, elapsedDays),
                topCategories
        );
    }

    /**
     * 그 달 요약 행. 아직 없으면(기록 · 목표 설정 전) 저장하지 않고 직전 달 목표를 이어받은 미리보기를 만든다.
     * 통계(하루 목표로 아낀 일수 계산)에서도 쓴다.
     */
    public MonthlySummary findOrPreview(Long memberId, YearMonth yearMonth) {
        LocalDate month = yearMonth.atDay(1);
        return monthlySummaryRepository.findByMemberIdAndMonth(memberId, month)
                .orElseGet(() -> monthlySummaryRepository.findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(memberId, month)
                        .map(previous -> MonthlySummary.createFollowing(previous, yearMonth))
                        .orElseGet(() -> MonthlySummary.create(memberRepository.getReferenceById(memberId), yearMonth)));
    }

    private List<DailySummary> findDailies(Long memberId, YearMonth yearMonth) {
        return dailySummaryRepository.findAllByMemberIdAndDateBetweenOrderByDateAsc(
                memberId, yearMonth.atDay(1), yearMonth.atEndOfMonth());
    }

    /** 지난 달은 전체, 이번 달은 오늘까지, 미래 달은 0일 */
    private int elapsedDays(YearMonth yearMonth) {
        LocalDate today = LocalDate.now(clock);
        YearMonth thisMonth = YearMonth.from(today);
        if (yearMonth.isBefore(thisMonth)) {
            return yearMonth.lengthOfMonth();
        }
        return yearMonth.equals(thisMonth) ? today.getDayOfMonth() : 0;
    }

    /** 기록이 없는 날은 지출 0원 → 달성으로 센다. 목표 미설정이면 null. */
    private Integer countAchievedDays(Long memberId, MonthlySummary monthly, int elapsedDays) {
        if (!monthly.hasBudget()) {
            return null;
        }
        Map<LocalDate, Long> expenseByDate = findDailies(memberId, monthly.getYearMonth()).stream()
                .collect(Collectors.toMap(DailySummary::getDate, DailySummary::getExpense));
        int achieved = 0;
        for (int day = 1; day <= elapsedDays; day++) {
            long expense = expenseByDate.getOrDefault(monthly.getYearMonth().atDay(day), 0L);
            if (Boolean.TRUE.equals(monthly.isGoalAchieved(expense))) {
                achieved++;
            }
        }
        return achieved;
    }

    private Integer budgetUsageRate(MonthlySummary monthly) {
        Integer budget = monthly.getBudgetAmount();
        if (budget == null || budget == 0) {
            return null;
        }
        return (int) (monthly.getTotalExpense() * 100 / budget);
    }

    private int ratio(long amount, long total) {
        return total <= 0 ? 0 : (int) (amount * 100 / total);
    }
}
