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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 가계부 화면용 일별 요약 (달력 한 달 = 최대 31행, 그룹 "일일 소비" 탭의 멤버별 오늘 지출).
 * 하루 목표와 달성 여부는 저장하지 않고 MonthlySummary 로 계산한다.
 * 이달 목표를 바꾸면 그 달 지난 날짜까지 모두 적용돼야 해서, 날짜별로 저장하면 목표 변경 때마다 어긋나기 때문이다.
 * <pre>
 * monthly.isGoalAchieved(daily.getExpense())   // 달력 스탬프 (목표 없으면 null)
 * monthly.getDailyRemaining(daily.getExpense()) // 오늘 남은 금액 (음수면 초과)
 * </pre>
 * 행이 없는 날은 지출 0원으로 본다.
 * expense / income 은 동시성 때문에 엔티티에서 더하지 않고 Repository 조건부 UPDATE 로 갱신한다.
 */
@Getter
@Entity
@Table(
        name = "daily_summary",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_daily_summary_member_date",
                columnNames = {"member_id", "date"}
        )
)
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DailySummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    /** 달력 날짜 아래 금액 */
    @Column(name = "expense", nullable = false)
    private long expense = 0L;

    /** 달력 수입 (+259.6만) */
    @Column(name = "income", nullable = false)
    private long income = 0L;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private DailySummary(Member member, LocalDate date) {
        this.member = member;
        this.date = date;
    }

    public static DailySummary create(Member member, LocalDate date) {
        return new DailySummary(member, date);
    }
}
