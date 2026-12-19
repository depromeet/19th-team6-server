package com.example.demo.entity.shouldibuy;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/** 살까말까 엔티티 단위 테스트용 (DB 없이 id 를 직접 채운다) */
final class ShouldIBuyFixtures {

    private ShouldIBuyFixtures() {
    }

    static Member member(long id) {
        Member member = Member.create(Provider.KAKAO, "kakao-" + id, "회원" + id, null);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    static ShouldIBuyPost post(long id, ShouldIBuyType type) {
        ShouldIBuyPost post = ShouldIBuyPost.builder()
                .author(member(1L))
                .type(type)
                .title("에어팟 살까")
                .content("이유")
                .closesAt(LocalDateTime.now().plusDays(1))
                .build();
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    static ShouldIBuyProduct product(long id, ShouldIBuyPost post, int sortOrder) {
        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, "상품" + sortOrder, 10000, null, List.of(), sortOrder);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    static ShouldIBuyComment comment(long id, ShouldIBuyPost post, ShouldIBuyComment parent) {
        ShouldIBuyComment comment = ShouldIBuyComment.create(post, parent, member(2L), "댓글", CommentVisibility.ALL,
                null, null, null);
        ReflectionTestUtils.setField(comment, "id", id);
        return comment;
    }
}
