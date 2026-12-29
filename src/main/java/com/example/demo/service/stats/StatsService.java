package com.example.demo.service.stats;

import com.example.demo.dto.stats.CategoryStatsResponse;
import com.example.demo.dto.stats.MonthlyStatsResponse;
import com.example.demo.dto.stats.ShouldIBuyStatsResponse;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyProductImage;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.stats.StatsErrorCode;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import com.example.demo.repository.transaction.CategoryExpenseSum;
import com.example.demo.repository.transaction.DateAmountSum;
import com.example.demo.repository.transaction.TransactionCategoryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import com.example.demo.service.transaction.LedgerService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 통계 탭: 월간 지출 · 살까말까로 아낀 금액 · 카테고리 상세.
 * "오늘" / "이번 달" 은 Clock(Asia/Seoul) 기준이고, 아직 오지 않은 달은 조회할 수 없다.
 * <p>
 * 지난달 비교("같은 기간"): 이번 달이면 지난달 1일 ~ 오늘과 같은 날짜(지난달이 더 짧으면 말일)까지,
 * 지난 달이면 그 전달 전체와 비교한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    static final int RECENT_MONTHS = 6;

    private final TransactionRepository transactionRepository;
    private final TransactionCategoryRepository categoryRepository;
    private final ShouldIBuyPostRepository shouldIBuyPostRepository;
    private final ShouldIBuyProductRepository shouldIBuyProductRepository;
    private final LedgerService ledgerService;
    private final Clock clock;

    public MonthlyStatsResponse getMonthly(Long memberId, YearMonth yearMonth) {
        validateNotFuture(yearMonth);
        List<CategoryExpenseSum> sums = transactionRepository.sumExpenseByCategory(
                memberId, yearMonth.atDay(1), yearMonth.atEndOfMonth());
        long totalExpense = sums.stream().mapToLong(CategoryExpenseSum::amount).sum();

        Period previous = previousPeriod(yearMonth);
        long previousExpense = transactionRepository.sumAmount(
                memberId, TransactionType.EXPENSE, previous.start(), previous.end());

        List<MonthlyStatsResponse.CategoryAmount> categories = sums.stream()
                .filter(sum -> sum.amount() > 0)
                .map(sum -> new MonthlyStatsResponse.CategoryAmount(sum.categoryId(), sum.categoryName(),
                        sum.categoryIconKey(), sum.amount(), ratio(sum.amount(), totalExpense)))
                .toList();
        return new MonthlyStatsResponse(yearMonth, totalExpense, previousExpense - totalExpense, categories);
    }

    public ShouldIBuyStatsResponse getShouldIBuy(Long memberId, YearMonth yearMonth) {
        validateNotFuture(yearMonth);
        List<ShouldIBuyPost> decided = shouldIBuyPostRepository.findMyDecidedBetween(
                memberId, yearMonth.atDay(1).atStartOfDay(), yearMonth.plusMonths(1).atDay(1).atStartOfDay());

        List<ShouldIBuyPost> notBought = decided.stream()
                .filter(post -> post.getDecision() == ShouldIBuyDecision.NOT_BUY)
                .toList();
        long boughtCount = decided.size() - notBought.size();

        Map<Long, List<ShouldIBuyProduct>> productsByPost = notBought.isEmpty() ? Map.of()
                : shouldIBuyProductRepository.findAllWithImagesByPostIdIn(
                        notBought.stream().map(ShouldIBuyPost::getId).toList()).stream()
                .collect(Collectors.groupingBy(product -> product.getShouldIBuyPost().getId()));

        List<ShouldIBuyStatsResponse.Item> items = new ArrayList<>();
        for (ShouldIBuyPost post : notBought) {
            List<ShouldIBuyProduct> products = productsByPost.getOrDefault(post.getId(), List.of());
            ShouldIBuyProduct saved = cheapest(products);
            items.add(new ShouldIBuyStatsResponse.Item(
                    post.getId(),
                    post.getTitle(),
                    saved == null ? null : saved.getName(),
                    saved == null ? null : thumbnailOf(saved),
                    saved == null ? 0 : saved.getPrice(),
                    decidedAt(post)));
        }
        items.sort(Comparator.comparingLong(ShouldIBuyStatsResponse.Item::savedAmount).reversed()
                .thenComparing(ShouldIBuyStatsResponse.Item::decidedAt, Comparator.reverseOrder())
                .thenComparing(ShouldIBuyStatsResponse.Item::shouldIBuyId, Comparator.reverseOrder()));

        long savedAmount = items.stream().mapToLong(ShouldIBuyStatsResponse.Item::savedAmount).sum();
        Integer dailyGoal = ledgerService.findOrPreview(memberId, yearMonth).getDailyGoal();
        Long savedDays = dailyGoal == null || dailyGoal <= 0 ? null : savedAmount / dailyGoal;

        return new ShouldIBuyStatsResponse(yearMonth, savedAmount, savedDays, notBought.size(), boughtCount, items);
    }

    public CategoryStatsResponse getCategory(Long memberId, Long categoryId, YearMonth yearMonth) {
        validateNotFuture(yearMonth);
        TransactionCategory category = categoryRepository.findById(categoryId)
                .filter(found -> found.getDeletedAt() == null && found.isUsableBy(memberId))
                .orElseThrow(() -> new BusinessException(TransactionErrorCode.CATEGORY_NOT_FOUND));

        // 최근 6개월 날짜별 합계 하나로 그 달 금액 · 지난달 같은 기간 금액 · 월별 추이를 모두 구한다
        YearMonth oldest = yearMonth.minusMonths(RECENT_MONTHS - 1);
        List<DateAmountSum> daily = transactionRepository.sumAmountByDate(
                memberId, categoryId, oldest.atDay(1), yearMonth.atEndOfMonth());

        Map<YearMonth, Long> byMonth = daily.stream()
                .collect(Collectors.groupingBy(sum -> YearMonth.from(sum.date()),
                        Collectors.summingLong(DateAmountSum::amount)));
        List<CategoryStatsResponse.MonthAmount> recentMonths = new ArrayList<>();
        for (YearMonth month = oldest; !month.isAfter(yearMonth); month = month.plusMonths(1)) {
            recentMonths.add(new CategoryStatsResponse.MonthAmount(month, byMonth.getOrDefault(month, 0L)));
        }
        long average = recentMonths.stream().mapToLong(CategoryStatsResponse.MonthAmount::amount).sum()
                / RECENT_MONTHS;

        long amount = byMonth.getOrDefault(yearMonth, 0L);
        Period previous = previousPeriod(yearMonth);
        long previousAmount = daily.stream()
                .filter(sum -> !sum.date().isBefore(previous.start()) && !sum.date().isAfter(previous.end()))
                .mapToLong(DateAmountSum::amount)
                .sum();

        long total = transactionRepository.sumAmount(
                memberId, category.getType(), yearMonth.atDay(1), yearMonth.atEndOfMonth());

        List<TransactionResponse> transactions = transactionRepository
                .findAllByMemberIdAndCategoryIdAndDateBetweenOrderByDateDescIdDesc(
                        memberId, categoryId, yearMonth.atDay(1), yearMonth.atEndOfMonth()).stream()
                .map(TransactionResponse::from)
                .toList();

        return new CategoryStatsResponse(yearMonth, category.getId(), category.getName(), category.getIconKey(),
                amount, ratio(amount, total), previousAmount - amount, recentMonths, average, transactions);
    }

    private void validateNotFuture(YearMonth yearMonth) {
        if (yearMonth.isAfter(YearMonth.now(clock))) {
            throw new BusinessException(StatsErrorCode.FUTURE_MONTH_NOT_ALLOWED);
        }
    }

    /** 지난달 비교 기간. 이번 달이면 지난달 1일 ~ 오늘과 같은 날짜(지난달이 더 짧으면 말일), 지난 달이면 그 전달 전체. */
    Period previousPeriod(YearMonth yearMonth) {
        LocalDate today = LocalDate.now(clock);
        YearMonth previous = yearMonth.minusMonths(1);
        if (yearMonth.equals(YearMonth.from(today))) {
            int lastDay = Math.min(today.getDayOfMonth(), previous.lengthOfMonth());
            return new Period(previous.atDay(1), previous.atDay(lastDay));
        }
        return new Period(previous.atDay(1), previous.atEndOfMonth());
    }

    /** 아낀 금액 기준 상품: BUY_OR_NOT 은 1개뿐, CHOICE 는 가장 싼 상품 (같으면 앞 선택지) */
    private ShouldIBuyProduct cheapest(List<ShouldIBuyProduct> products) {
        return products.stream()
                .min(Comparator.comparingInt(ShouldIBuyProduct::getPrice)
                        .thenComparingInt(ShouldIBuyProduct::getSortOrder))
                .orElse(null);
    }

    private String thumbnailOf(ShouldIBuyProduct product) {
        return product.getImages().stream()
                .min(Comparator.comparingInt(ShouldIBuyProductImage::getSortOrder))
                .map(ShouldIBuyProductImage::getImageUrl)
                .orElse(null);
    }

    private LocalDateTime decidedAt(ShouldIBuyPost post) {
        return post.getClosedAt() != null ? post.getClosedAt() : post.getClosesAt();
    }

    private int ratio(long amount, long total) {
        return total <= 0 ? 0 : (int) (amount * 100 / total);
    }

    record Period(LocalDate start, LocalDate end) {
    }
}
