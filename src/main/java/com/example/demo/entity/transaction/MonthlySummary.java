package com.example.demo.entity.transaction;

import com.example.demo.entity.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 가계부 화면용 월별 요약 (홈 상단 한 달 지출 / 수입 / 남은 예산, 이달 목표).
 * month 는 해당 월 1일로 저장한다. (YEAR_MONTH 는 MySQL 예약어, MONTH 는 H2 예약어라 컬럼명은 summary_month)
 * 사용자는 이달 목표만 입력하고, 하루 목표 · 달성 여부는 이 엔티티에서 계산한다.
 * totalExpense / totalIncome 은 DailySummary 와 같은 트랜잭션에서 Repository 조건부 UPDATE 로 갱신한다.
 * <pre>
 * &#64;Modifying
 * &#64;Query("UPDATE MonthlySummary m SET m.totalExpense = m.totalExpense + :amount WHERE m.id = :id")
 * void addExpense(Long id, long amount);
 * </pre>
 */
@Getter
@Entity
@Table(
        name = "monthly_summary",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_monthly_summary_member_month",
                columnNames = {"member_id", "summary_month"}
        )
)
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MonthlySummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 해당 월 1일 (2026-12-01) */
    @Column(name = "summary_month", nullable = false)
    private LocalDate month;

    /** 한 달 지출 (-342,000) */
    @Column(name = "total_expense", nullable = false)
    private long totalExpense = 0L;

    /** 한 달 수입 (+750,000) */
    @Column(name = "total_income", nullable = false)
    private long totalIncome = 0L;

    /**
     * 이달 목표 (450,000). null 이면 아직 설정 안 함. 새 달은 직전 달 목표를 복사한다 ({@link #createFollowing}).
     * iOS 는 이달 목표를 MonthlyBudget 으로 따로 두지만, 테이블 분리는 아직 하지 않고 여기에 둔다.
     */
    @Column(name = "budget_amount")
    private Integer budgetAmount;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private MonthlySummary(Member member, LocalDate month, Integer budgetAmount) {
        this.member = member;
        this.month = month;
        this.budgetAmount = budgetAmount;
    }

    /** 첫 달 (복사할 목표가 없을 때) */
    public static MonthlySummary create(Member member, YearMonth yearMonth) {
        return new MonthlySummary(member, yearMonth.atDay(1), null);
    }

    /**
     * 새 달. 직전에 기록이 있던 달의 목표를 그대로 가져온다 ("12월도 450,000원으로 시작해요").
     * 중간에 비어 있는 달이 있어도 가장 최근 달(previous)의 목표를 쓴다.
     */
    public static MonthlySummary createFollowing(MonthlySummary previous, YearMonth yearMonth) {
        if (!yearMonth.isAfter(previous.getYearMonth())) {
            throw new IllegalArgumentException("이전 달보다 뒤의 달만 만들 수 있습니다.");
        }
        return new MonthlySummary(previous.getMember(), yearMonth.atDay(1), previous.getBudgetAmount());
    }

    public YearMonth getYearMonth() {
        return YearMonth.from(month);
    }

    /** 이달 목표 변경 → 하루 목표 · 달성 여부가 계산값이라 그 달 지난 날짜까지 바로 적용된다. */
    public void changeBudgetAmount(int budgetAmount) {
        if (budgetAmount < 0) {
            throw new IllegalArgumentException("목표 금액은 0 이상이어야 합니다.");
        }
        this.budgetAmount = budgetAmount;
    }

    public boolean hasBudget() {
        return budgetAmount != null;
    }

    /** 하루 목표 = 이달 목표 ÷ 그 달 일수, 1원 미만 버림 (500,000 ÷ 31 = 16,129). 목표 미설정이면 null. */
    public Integer getDailyGoal() {
        if (budgetAmount == null) {
            return null;
        }
        return budgetAmount / getYearMonth().lengthOfMonth();
    }

    /**
     * 그 날 지출이 하루 목표 이하면 달성. 목표 미설정이면 null (iOS 모델 Bool? — 목표 없음과 초과를 구분).
     * TODO 목표와 같은 금액을 달성으로 볼지는 기획 미확인 (현재 이하 = 달성).
     */
    public Boolean isGoalAchieved(long dailyExpense) {
        Integer dailyGoal = getDailyGoal();
        if (dailyGoal == null) {
            return null;
        }
        return dailyExpense <= dailyGoal;
    }

    /** 오늘 남은 금액 = 하루 목표 - 그 날 지출 (음수면 "오늘 초과한 금액"). 목표 미설정이면 null. */
    public Long getDailyRemaining(long dailyExpense) {
        Integer dailyGoal = getDailyGoal();
        if (dailyGoal == null) {
            return null;
        }
        return dailyGoal - dailyExpense;
    }

    /** 남은 예산 = 이달 목표 - 한 달 지출 (음수면 초과). 목표 미설정이면 null. */
    public Long getRemainingBudget() {
        if (budgetAmount == null) {
            return null;
        }
        return budgetAmount - totalExpense;
    }
}
