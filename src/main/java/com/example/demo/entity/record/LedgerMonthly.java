package com.example.demo.entity.record;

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
 * ledger_month 는 해당 월 1일로 저장한다. (YEAR_MONTH 는 MySQL 예약어)
 * totalExpense / totalIncome 은 LedgerDaily 와 같은 트랜잭션에서 Repository 조건부 UPDATE 로 갱신한다.
 * <pre>
 * &#64;Modifying
 * &#64;Query("UPDATE LedgerMonthly m SET m.totalExpense = m.totalExpense + :amount WHERE m.id = :id")
 * void addExpense(Long id, long amount);
 * </pre>
 */
@Getter
@Entity
@Table(
        name = "ledger_monthly",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_monthly_member_month", columnNames = {"member_id", "ledger_month"})
)
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerMonthly {

    /** 하루 목표는 100원 단위로 내림한다. */
    private static final int DAILY_GOAL_UNIT = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 해당 월 1일 (2026-12-01) */
    @Column(name = "ledger_month", nullable = false)
    private LocalDate ledgerMonth;

    /** 한 달 지출 (-342,000) */
    @Column(name = "total_expense", nullable = false)
    private long totalExpense = 0L;

    /** 한 달 수입 (+750,000) */
    @Column(name = "total_income", nullable = false)
    private long totalIncome = 0L;

    /**
     * 이달 목표 (450,000). null 이면 아직 설정 안 함.
     * 새 달의 기본값(지난달 복사 / 0)은 기획 확정 후 서비스에서 채운다.
     */
    @Column(name = "goal_amount")
    private Integer goalAmount;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private LedgerMonthly(Member member, LocalDate ledgerMonth) {
        this.member = member;
        this.ledgerMonth = ledgerMonth;
    }

    public static LedgerMonthly create(Member member, YearMonth yearMonth) {
        return new LedgerMonthly(member, yearMonth.atDay(1));
    }

    public YearMonth getYearMonth() {
        return YearMonth.from(ledgerMonth);
    }

    /** 이달 목표 변경 → 하루 목표가 계산값이라 그 달 모든 날짜에 바로 적용된다. */
    public void changeGoal(int goalAmount) {
        if (goalAmount < 0) {
            throw new IllegalArgumentException("목표 금액은 0 이상이어야 합니다.");
        }
        this.goalAmount = goalAmount;
    }

    public boolean hasGoal() {
        return goalAmount != null;
    }

    /** 하루 목표 = 이달 목표 ÷ 그 달 일수 (100원 단위 내림). 목표 미설정이면 null. */
    public Integer getDailyGoal() {
        if (goalAmount == null) {
            return null;
        }
        int perDay = goalAmount / getYearMonth().lengthOfMonth();
        return perDay / DAILY_GOAL_UNIT * DAILY_GOAL_UNIT;
    }

    /** 남은 예산 = 이달 목표 - 한 달 지출 (음수면 초과). 목표 미설정이면 null. */
    public Long getRemainingBudget() {
        if (goalAmount == null) {
            return null;
        }
        return goalAmount - totalExpense;
    }
}
