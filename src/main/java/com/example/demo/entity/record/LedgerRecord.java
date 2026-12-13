package com.example.demo.entity.record;

import com.example.demo.global.entity.BaseTimeEntity;
import com.example.demo.entity.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 일일 내역. java.lang.Record 와 이름이 겹쳐서 클래스명만 LedgerRecord, 테이블명은 record.
 * 공유할 채팅방은 RecordShare 로 고른다 (고르지 않은 내역은 나만 본다).
 */
@Getter
@Entity
@Table(
        name = "record",
        indexes = @Index(name = "idx_record_member_date", columnList = "member_id, spent_date")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LedgerRecord extends BaseTimeEntity {

    /** 내용 최대 글자 수 ("2/20") */
    public static final int MAX_TITLE_LENGTH = 20;

    /** "최대 99,999,999원까지 입력할 수 있어요" */
    public static final int MAX_AMOUNT = 99_999_999;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LedgerType type;

    /** 편의점, 김밥 */
    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(nullable = false)
    private int amount;

    @Column(name = "spent_date", nullable = false)
    private LocalDate spentDate;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private LedgerRecord(Member member, Category category, String title, int amount, LocalDate spentDate) {
        this.member = member;
        this.title = title;
        this.amount = amount;
        this.spentDate = spentDate;
        changeCategory(category);
    }

    public static LedgerRecord create(Member member, Category category, String title, int amount, LocalDate spentDate) {
        validateTitle(title);
        validateAmount(amount);
        return new LedgerRecord(member, category, title, amount, spentDate);
    }

    /**
     * 날짜가 다른 달로 바뀌면 이전 날짜/달의 요약 차감 + 새 날짜/달의 요약 가산은 서비스에서 처리한다.
     */
    public void update(Category category, String title, int amount, LocalDate spentDate) {
        validateTitle(title);
        validateAmount(amount);
        changeCategory(category);
        this.title = title;
        this.amount = amount;
        this.spentDate = spentDate;
    }

    /** 카테고리 삭제 시 같은 타입의 '기타'로 옮긴다. 타입이 같아서 요약 금액은 바뀌지 않는다. */
    public void moveCategory(Category fallback) {
        fallback.validateReplacementOf(this.category);
        this.category = fallback;
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public boolean isExpense() {
        return type == LedgerType.EXPENSE;
    }

    public boolean isOwner(Long memberId) {
        return member.getId().equals(memberId);
    }

    /** 내역 타입은 카테고리 타입을 따른다 (둘이 어긋나지 않게) */
    private void changeCategory(Category category) {
        this.category = category;
        this.type = category.getType();
    }

    /** 즐겨찾기(RecordFavorite)도 같은 규칙을 쓴다. */
    static void validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("내용을 입력해 주세요.");
        }
        // DB VARCHAR(n) 은 코드 포인트 기준으로 세므로 length() 대신 codePointCount 로 맞춘다.
        if (title.codePointCount(0, title.length()) > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("내용은 최대 " + MAX_TITLE_LENGTH + "자까지 입력할 수 있어요.");
        }
    }

    static void validateAmount(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("금액은 0보다 커야 합니다.");
        }
        if (amount > MAX_AMOUNT) {
            throw new IllegalArgumentException("최대 99,999,999원까지 입력할 수 있어요.");
        }
    }
}
