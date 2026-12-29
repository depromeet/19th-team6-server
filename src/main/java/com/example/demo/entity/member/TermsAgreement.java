package com.example.demo.entity.member;

import com.example.demo.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원별 약관 동의 기록 (1회원 1행, 온보딩 때 저장).
 * 필수 항목(만 14세 · 이용약관 · 개인정보)은 동의해야만 온보딩을 끝낼 수 있어서 항상 동의 상태이고 동의 시각만 남긴다.
 * 마케팅 수신은 선택이고 나중에 철회 · 재동의할 수 있어서 동의 여부와 마지막으로 바꾼 시각을 따로 둔다.
 */
@Getter
@Entity
@Table(name = "terms_agreement")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermsAgreement extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, unique = true)
    private Long memberId;

    /** 만 14세 이상 */
    @Column(name = "age14_agreed", nullable = false)
    private boolean age14Agreed;

    @Column(name = "age14_agreed_at", nullable = false)
    private LocalDateTime age14AgreedAt;

    /** 서비스 이용약관 */
    @Column(name = "terms_agreed", nullable = false)
    private boolean termsAgreed;

    @Column(name = "terms_agreed_at", nullable = false)
    private LocalDateTime termsAgreedAt;

    /** 개인정보 수집 · 이용 */
    @Column(name = "privacy_agreed", nullable = false)
    private boolean privacyAgreed;

    @Column(name = "privacy_agreed_at", nullable = false)
    private LocalDateTime privacyAgreedAt;

    /** 마케팅 정보 수신 (선택, 철회 가능) */
    @Column(name = "marketing_agreed", nullable = false)
    private boolean marketingAgreed;

    /** 마케팅 동의 여부를 마지막으로 정한 시각 (동의 · 미동의 · 철회 모두) */
    @Column(name = "marketing_updated_at", nullable = false)
    private LocalDateTime marketingUpdatedAt;

    private TermsAgreement(Long memberId, boolean marketingAgreed, LocalDateTime now) {
        this.memberId = Objects.requireNonNull(memberId);
        this.age14Agreed = true;
        this.age14AgreedAt = now;
        this.termsAgreed = true;
        this.termsAgreedAt = now;
        this.privacyAgreed = true;
        this.privacyAgreedAt = now;
        this.marketingAgreed = marketingAgreed;
        this.marketingUpdatedAt = now;
    }

    /** 필수 항목은 모두 동의한 것으로 기록한다 (동의 여부는 요청 DTO 가 검사한다). */
    public static TermsAgreement agree(Long memberId, boolean marketingAgreed, LocalDateTime now) {
        return new TermsAgreement(memberId, marketingAgreed, Objects.requireNonNull(now));
    }

    /** 마케팅 수신 동의 · 철회 */
    public void updateMarketing(boolean agreed, LocalDateTime now) {
        this.marketingAgreed = agreed;
        this.marketingUpdatedAt = Objects.requireNonNull(now);
    }
}
