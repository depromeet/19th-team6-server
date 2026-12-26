package com.example.demo.dto.community;

import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * 커뮤니티 목록 커서. 정렬은 createdAt 내림차순 → (같은 시각이면) POST, SHOULD_I_BUY 순 → id 내림차순.
 * 앱에는 "{createdAt}|{type}|{id}" 를 Base64(URL-safe) 로 감싼 문자열로 준다.
 * 일반 글 목록 · 북마크 목록은 type 이 항상 POST 다 (북마크 목록의 id 는 북마크 id).
 */
public record CommunityCursor(LocalDateTime createdAt, CommunityFeedItemType type, long id) {

    /** 첫 페이지: 모든 행이 이 커서 "다음" 이다. */
    public static final CommunityCursor FIRST =
            new CommunityCursor(LocalDateTime.of(9999, 12, 31, 0, 0), CommunityFeedItemType.POST, Long.MAX_VALUE);

    /** null · 빈 값이면 첫 페이지. 형식이 틀리면 400(P004). */
    public static CommunityCursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return FIRST;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");
            if (parts.length != 3) {
                throw new IllegalArgumentException(raw);
            }
            return new CommunityCursor(LocalDateTime.parse(parts[0]), CommunityFeedItemType.valueOf(parts[1]),
                    Long.parseLong(parts[2]));
        } catch (RuntimeException e) {
            throw new BusinessException(CommunityErrorCode.INVALID_CURSOR);
        }
    }

    public static String encode(LocalDateTime createdAt, CommunityFeedItemType type, long id) {
        String raw = createdAt + "|" + type.name() + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** 같은 createdAt 인 일반 글은 id 가 이 값보다 작아야 다음이다 (SHOULD_I_BUY 커서면 같은 시각 일반 글은 이미 지나감). */
    public long postIdLimit() {
        return type == CommunityFeedItemType.POST ? id : 0L;
    }

    /** 같은 createdAt 인 살까말까는 id 가 이 값보다 작아야 다음이다 (POST 커서면 같은 시각 살까말까는 아직 전부 남음). */
    public long shouldIBuyIdLimit() {
        return type == CommunityFeedItemType.SHOULD_I_BUY ? id : Long.MAX_VALUE;
    }
}
