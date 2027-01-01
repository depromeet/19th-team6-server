package com.example.demo.entity.shouldibuy;

import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.comment;
import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.member;
import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.post;
import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.entity.member.Member;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShouldIBuyCommentTest {

    private final Member writer = member(2L);

    @Test
    void 답글을_달_수_있다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyComment parent = comment(100L, post, null);

        ShouldIBuyComment reply = ShouldIBuyComment.create(post, parent, writer, "답글", CommentVisibility.ALL,
                null, null, null);

        assertThat(reply.isReply()).isTrue();
        assertThat(reply.getParent()).isSameAs(parent);
    }

    @Test
    void 답글의_부모는_최상위_댓글이어야_한다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyComment reply = comment(101L, post, comment(100L, post, null));

        assertThatThrownBy(() -> ShouldIBuyComment.create(post, reply, writer, "답글의 답글", CommentVisibility.ALL,
                null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 멘션은_답글에만_남길_수_있다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyComment parent = comment(100L, post, null);

        assertThatThrownBy(() -> ShouldIBuyComment.create(post, null, writer, writer, "멘션", CommentVisibility.ALL,
                null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        ShouldIBuyComment reply = ShouldIBuyComment.create(post, parent, writer, writer, "멘션", CommentVisibility.ALL,
                null, null, null);
        assertThat(reply.getParent()).isSameAs(parent);
        assertThat(reply.getMentionedMember()).isSameAs(writer);
    }

    @Test
    void 다른_살까말까의_댓글에는_답글을_달_수_없다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyComment otherParent = comment(100L, post(2L, ShouldIBuyType.BUY_OR_NOT), null);

        assertThatThrownBy(() -> ShouldIBuyComment.create(post, otherParent, writer, "답글", CommentVisibility.ALL,
                null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 살까말까는_투표_타입을_스냅샷으로_저장한다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        ShouldIBuyComment comment = ShouldIBuyComment.create(post, null, writer, "사", CommentVisibility.ALL,
                VoteType.BUY, null, null);

        assertThat(comment.getVotedType()).isEqualTo(VoteType.BUY);
        assertThat(comment.getVotedProduct()).isNull();
    }

    @Test
    void 뭐살까는_투표한_선택지를_스냅샷으로_저장한다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.CHOICE);
        ShouldIBuyProduct a = product(10L, post, 0);

        ShouldIBuyComment comment = ShouldIBuyComment.create(post, null, writer, "A", CommentVisibility.ALL,
                null, a, null);

        assertThat(comment.getVotedProduct()).isSameAs(a);
    }

    @Test
    void 유형에_맞지_않는_투표_스냅샷은_예외() {
        ShouldIBuyPost buyOrNot = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyPost choice = post(2L, ShouldIBuyType.CHOICE);
        ShouldIBuyProduct otherProduct = product(20L, post(3L, ShouldIBuyType.CHOICE), 0);

        assertThatThrownBy(() -> ShouldIBuyComment.create(choice, null, writer, "c", CommentVisibility.ALL,
                VoteType.BUY, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ShouldIBuyComment.create(buyOrNot, null, writer, "c", CommentVisibility.ALL,
                null, product(10L, buyOrNot, 0), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ShouldIBuyComment.create(choice, null, writer, "c", CommentVisibility.ALL,
                null, otherProduct, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 사진만_있는_댓글은_내용이_null() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        ShouldIBuyComment comment = ShouldIBuyComment.create(post, null, writer, "  ", CommentVisibility.ALL,
                null, null, List.of("a", "b"));

        assertThat(comment.getContent()).isNull();
        assertThat(comment.getImages()).extracting(ShouldIBuyCommentImage::getSortOrder).containsExactly(0, 1);
    }

    @Test
    void 글과_사진이_모두_없으면_예외() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        assertThatThrownBy(() -> ShouldIBuyComment.create(post, null, writer, null, CommentVisibility.ALL,
                null, null, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ShouldIBuyComment.create(post, null, writer, " ", CommentVisibility.ALL,
                null, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 사진은_최대_3장_내용은_500자() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        assertThatThrownBy(() -> ShouldIBuyComment.create(post, null, writer, "c", CommentVisibility.ALL,
                null, null, List.of("a", "b", "c", "d"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ShouldIBuyComment.create(post, null, writer, "가".repeat(501), CommentVisibility.ALL,
                null, null, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
