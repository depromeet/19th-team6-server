package com.example.demo.client.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 카카오 사용자 정보 조회(GET /v2/user/me) 응답 중 필요한 필드만 매핑.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoUserResponse(
        Long id,
        @JsonProperty("kakao_account") KakaoAccount kakaoAccount
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KakaoAccount(Profile profile) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Profile(
            String nickname,
            @JsonProperty("profile_image_url") String profileImageUrl
    ) {
    }

    public String nickname() {
        Profile profile = profile();
        return profile == null ? null : profile.nickname();
    }

    public String profileImageUrl() {
        Profile profile = profile();
        return profile == null ? null : profile.profileImageUrl();
    }

    private Profile profile() {
        return kakaoAccount == null ? null : kakaoAccount.profile();
    }
}
