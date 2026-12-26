package com.example.demo.entity.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.community.CommunityCursor;
import com.example.demo.dto.community.CommunityFeedItemType;
import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.global.exception.BusinessException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommunityPostTest {

    private final Member author = Member.create(Provider.KAKAO, "1", "뭉치", null);

    @Test
    void 제목_내용_사진_개수_규칙() {
        assertThat(CommunityPost.create(author, CommunityTopic.FREE, "가".repeat(40), "가".repeat(1000),
                List.of("https://a", "https://b", "https://c")).imageUrls()).hasSize(3);
        // 이모지는 코드 포인트 1자로 센다
        CommunityPost.create(author, CommunityTopic.FREE, "😀".repeat(40), "내용", null);

        assertInvalid(() -> CommunityPost.create(author, null, "제목", "내용", null));
        assertInvalid(() -> CommunityPost.create(author, CommunityTopic.FREE, " ", "내용", null));
        assertInvalid(() -> CommunityPost.create(author, CommunityTopic.FREE, "가".repeat(41), "내용", null));
        assertInvalid(() -> CommunityPost.create(author, CommunityTopic.FREE, "제목", "", null));
        assertInvalid(() -> CommunityPost.create(author, CommunityTopic.FREE, "제목", "가".repeat(1001), null));
        assertInvalid(() -> CommunityPost.create(author, CommunityTopic.FREE, "제목", "내용",
                List.of("https://a", "https://b", "https://c", "https://d")));
    }

    @Test
    void 수정하면_사진을_순서대로_교체한다() {
        CommunityPost post = CommunityPost.create(author, CommunityTopic.FREE, "제목", "내용",
                List.of("https://a", "https://b"));

        post.update(CommunityTopic.QUESTION, "새 제목", "새 내용", List.of("https://c", "https://a"));

        assertThat(post.getTopic()).isEqualTo(CommunityTopic.QUESTION);
        assertThat(post.imageUrls()).containsExactly("https://c", "https://a");
        assertThat(post.getImages()).extracting(CommunityPostImage::getSortOrder).containsExactly(0, 1);
    }

    @Test
    void 댓글은_내용이나_사진이_있어야_한다() {
        CommunityPost post = CommunityPost.create(author, CommunityTopic.FREE, "제목", "내용", null);
        CommunityComment parent = CommunityComment.create(post, null, author, null, List.of("https://img"));
        assertThat(parent.getContent()).isNull();

        assertInvalid(() -> CommunityComment.create(post, null, author, " ", List.of()));
        assertInvalid(() -> CommunityComment.create(post, null, author, "가".repeat(501), null));
    }

    @Test
    void 미리보기는_앞_100자() {
        assertThat(CommunityPostSummaryResponse.preview("짧은 글")).isEqualTo("짧은 글");
        assertThat(CommunityPostSummaryResponse.preview("😀".repeat(101))).isEqualTo("😀".repeat(100));
    }

    @Test
    void 커서는_인코딩한_값으로_되돌아오고_형식이_틀리면_예외() {
        LocalDateTime at = LocalDateTime.of(2026, 12, 27, 12, 0, 0, 123_456_000);
        CommunityCursor cursor = CommunityCursor.decode(
                CommunityCursor.encode(at, CommunityFeedItemType.SHOULD_I_BUY, 42));

        assertThat(cursor).isEqualTo(new CommunityCursor(at, CommunityFeedItemType.SHOULD_I_BUY, 42));
        assertThat(cursor.postIdLimit()).isZero();
        assertThat(cursor.shouldIBuyIdLimit()).isEqualTo(42);
        assertThat(CommunityCursor.decode(null)).isEqualTo(CommunityCursor.FIRST);
        assertThatThrownBy(() -> CommunityCursor.decode("!!!")).isInstanceOf(BusinessException.class);
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfAny(IllegalArgumentException.class, NullPointerException.class);
    }
}
