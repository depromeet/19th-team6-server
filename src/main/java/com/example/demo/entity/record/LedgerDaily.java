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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 가계부 화면용 일별 요약 (달력 한 달 = 최대 31행, 그룹 "일일 소비" 탭의 멤버별 오늘 지출).
 * 하루 목표는 LedgerMonthly.getDailyGoal() 로 계산한다 (날짜별로 저장하지 않음).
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
    private long totalExpense = 0L;

    /** 달력 수입 (+259.6만) */
    @Column(name = "total_income", nullable = false)
    private long totalIncome = 0L;

    /**
     * 달력 체크 스탬프.
     * TODO 월 목표를 바꾸면 그 달 모든 날짜의 하루 목표가 바뀌므로, 저장값은 목표 변경 시 어긋난다.
     *      조회 시 totalExpense <= LedgerMonthly.getDailyGoal() 로 계산하고 이 컬럼은 제거하는 방향을 제안 (PR 참고).
     */
    @Column(name = "goal_achieved", nullable = false)
    private boolean goalAchieved = true;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private LedgerDaily(Member member, LocalDate ledgerDate) {
        this.member = member;
        this.ledgerDate = ledgerDate;
    }

    public static LedgerDaily create(Member member, LocalDate ledgerDate) {
        return new LedgerDaily(member, ledgerDate);
    }
}
