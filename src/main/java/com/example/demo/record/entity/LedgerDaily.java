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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 가계부 화면용 일별 요약 (달력 한 달 = 최대 31행).
 * totalExpense / totalIncome 은 동시성 때문에 엔티티에서 더하지 않고 Repository 조건부 UPDATE 로 갱신한다.
 */
@Getter
@Entity
@Table(
        name = "ledger_daily",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_member_date", columnNames = {"member_id", "ledger_date"})
)
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerDaily {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "ledger_date", nullable = false)
    private LocalDate ledgerDate;

    /** 달력 날짜 아래 금액 */
    @Column(name = "total_expense", nullable = false)
    private int totalExpense = 0;

    /** 달력 수입 (+259.6만) */
    @Column(name = "total_income", nullable = false)
    private int totalIncome = 0;

    /** 그날 목표 (지난 날짜는 고정) */
    @Column(name = "goal_amount", nullable = false)
    private int goalAmount;

    /** 달력 체크 스탬프 */
    @Column(name = "goal_achieved", nullable = false)
    private boolean goalAchieved = true;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private LedgerDaily(Member member, LocalDate ledgerDate, int goalAmount) {
        this.member = member;
        this.ledgerDate = ledgerDate;
        this.goalAmount = goalAmount;
    }

    /** 그날 목표는 생성 시점의 member.dailyGoal 로 고정한다. */
    public static LedgerDaily create(Member member, LocalDate ledgerDate) {
        return new LedgerDaily(member, ledgerDate, member.getDailyGoal());
    }
}
