package com.example.demo.entity.member;

import com.example.demo.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
        name = "member",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_member_provider", columnNames = {"provider", "provider_id"}),
                @UniqueConstraint(name = "uk_member_community_nickname", columnNames = "community_nickname")
        }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    public static final int MAX_COMMUNITY_NICKNAME_LENGTH = 10;

    /** 탈퇴한 회원을 보여 줄 때 닉네임 · 커뮤니티 닉네임 대신 쓰는 이름 */
    public static final String WITHDRAWN_NICKNAME = "탈퇴한 뭉치";

    /** 탈퇴하면 provider_id 를 이 접두사 + 회원 id 로 바꿔서 같은 소셜 계정으로 다시 가입할 수 있게 한다. */
    static final String WITHDRAWN_PROVIDER_ID_PREFIX = "withdrawn:";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(name = "provider_id", nullable = false)
    private String providerId;

    /** 탈퇴하면 "탈퇴한 뭉치" ({@link #WITHDRAWN_NICKNAME}) */
    @Column(nullable = false, length = 30)
    private String nickname;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    /** 커뮤니티에서 쓰는 닉네임 (설정 전이면 null, 다른 회원과 중복 불가) */
    @Column(name = "community_nickname", length = MAX_COMMUNITY_NICKNAME_LENGTH)
    private String communityNickname;

    /** 탈퇴 시각. 커뮤니티 글 · 댓글 · 채팅이 회원을 참조해서 행은 지우지 않고 익명화한다. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /** 온보딩(약관 동의 + 닉네임 설정)을 끝낸 시각. 소셜 로그인으로 가입만 하고 온보딩 전이면 null */
    @Column(name = "onboarding_completed_at")
    private LocalDateTime onboardingCompletedAt;

    private Member(Provider provider, String providerId, String nickname, String profileImageUrl) {
        this.provider = provider;
        this.providerId = providerId;
        this.nickname = nickname;
        this.profileImageUrl = profileImageUrl;
    }

    public static Member create(Provider provider, String providerId, String nickname, String profileImageUrl) {
        return new Member(provider, providerId, nickname, profileImageUrl);
    }

    public void updateProfile(String nickname, String profileImageUrl) {
        this.nickname = nickname;
        this.profileImageUrl = profileImageUrl;
    }

    /** 형식(1~10자, 한글 · 영어 · 숫자)은 요청 DTO 가 검사하고, 중복은 서비스가 검사한다. */
    public void updateCommunityNickname(String communityNickname) {
        this.communityNickname = communityNickname;
    }

    /** 온보딩 완료: 닉네임을 저장하고 완료 시각을 남긴다. 형식은 요청 DTO 가, 중복 완료는 서비스가 검사한다. */
    public void completeOnboarding(String nickname, LocalDateTime now) {
        this.nickname = Objects.requireNonNull(nickname);
        this.onboardingCompletedAt = Objects.requireNonNull(now);
    }

    public boolean isOnboardingCompleted() {
        return onboardingCompletedAt != null;
    }

    public boolean hasCommunityNickname() {
        return communityNickname != null;
    }

    /**
     * 탈퇴: 닉네임은 "탈퇴한 뭉치" 로 덮어쓰고 프로필 사진 · 커뮤니티 닉네임은 비우고(커뮤니티 닉네임은 다른 회원이 다시 쓸 수 있다)
     * provider_id 를 바꿔서 같은 소셜 계정으로 로그인하면 새 회원으로 가입되게 한다.
     */
    public void withdraw(LocalDateTime now) {
        this.deletedAt = Objects.requireNonNull(now);
        this.providerId = WITHDRAWN_PROVIDER_ID_PREFIX + id;
        this.nickname = WITHDRAWN_NICKNAME;
        this.profileImageUrl = null;
        this.communityNickname = null;
    }

    public boolean isWithdrawn() {
        return deletedAt != null;
    }

    /** 응답에 보여 줄 닉네임 (탈퇴했으면 "탈퇴한 뭉치") */
    public String displayNickname() {
        return isWithdrawn() ? WITHDRAWN_NICKNAME : nickname;
    }

    /** 응답에 보여 줄 커뮤니티 닉네임 (탈퇴했으면 "탈퇴한 뭉치", 설정 전이면 null) */
    public String displayCommunityNickname() {
        return isWithdrawn() ? WITHDRAWN_NICKNAME : communityNickname;
    }
}
