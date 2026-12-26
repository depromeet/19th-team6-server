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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(name = "provider_id", nullable = false)
    private String providerId;

    @Column(nullable = false, length = 30)
    private String nickname;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    /** 커뮤니티에서 쓰는 닉네임 (설정 전이면 null, 다른 회원과 중복 불가) */
    @Column(name = "community_nickname", length = MAX_COMMUNITY_NICKNAME_LENGTH)
    private String communityNickname;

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

    public boolean hasCommunityNickname() {
        return communityNickname != null;
    }
}
