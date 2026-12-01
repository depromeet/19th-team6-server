package com.example.demo.record.entity;

import com.example.demo.member.entity.Member;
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
 * 가계부 화면용 월별 요약 (캘린더 상단 한 달 전체 -지출 / +수입).
 * ledger_month 는 해당 월 1일로 저장한다. (YEAR_MONTH 는 MySQL 예약어)
 * totalExpense / totalIncome 은 LedgerDaily 와 같은 트랜잭션에서 Repository 조건부 UPDATE 로 갱신한다.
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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 해당 월 1일 (2026-12-01) */
    @Column(name = "ledger_month", nullable = false)
    private LocalDate ledgerMonth;

    /** 캘린더 상단 한 달 지출 (-) */
    @Column(name = "total_expense", nullable = false)
    private int totalExpense = 0;

    /** 캘린더 상단 한 달 수입 (+) */
    @Column(name = "total_income", nullable = false)
    private int totalIncome = 0;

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
}
