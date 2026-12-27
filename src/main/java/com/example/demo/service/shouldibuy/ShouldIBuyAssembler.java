package com.example.demo.service.shouldibuy;

import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.MyVoteResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyAuthorResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.dto.shouldibuy.ShouldIBuySummaryResponse;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import com.example.demo.repository.shouldibuy.PostCount;
import com.example.demo.repository.shouldibuy.ShouldIBuyCommentRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyVoteRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 살까말까 목록 응답 조립. 글 수와 상관없이 쿼리 3번(상품+사진 / 내 투표 / 댓글 수)으로 채운다.
 * 넘기는 글은 작성자를 fetch join 해서 가져와야 한다.
 */
@Component
@RequiredArgsConstructor
class ShouldIBuyAssembler {

    private final ShouldIBuyProductRepository productRepository;
    private final ShouldIBuyVoteRepository voteRepository;
    private final ShouldIBuyCommentRepository commentRepository;

    List<ShouldIBuySummaryResponse> toSummaries(List<ShouldIBuyPost> posts, Long viewerId, LocalDateTime now) {
        return toSummaries(posts, viewerId, now, false);
    }

    /** communityView 면 작성자를 커뮤니티 닉네임으로 보여 준다 (작성자도 그룹 멤버도 아닌 사람이 볼 때). */
    List<ShouldIBuySummaryResponse> toSummaries(List<ShouldIBuyPost> posts, Long viewerId, LocalDateTime now,
                                                boolean communityView) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(ShouldIBuyPost::getId).toList();

        Map<Long, List<ShouldIBuyProduct>> products = productRepository.findAllWithImagesByPostIdIn(postIds).stream()
                .collect(Collectors.groupingBy(product -> product.getShouldIBuyPost().getId()));
        Map<Long, ShouldIBuyVote> myVotes = voteRepository.findAllByShouldIBuyPostIdInAndMemberId(postIds, viewerId)
                .stream()
                .collect(Collectors.toMap(vote -> vote.getShouldIBuyPost().getId(), Function.identity()));
        Map<Long, Long> commentCounts = commentRepository.countByPostIds(postIds).stream()
                .collect(Collectors.toMap(PostCount::postId, PostCount::count));

        return posts.stream()
                .map(post -> new ShouldIBuySummaryResponse(
                        post.getId(),
                        post.getType(),
                        post.getTitle(),
                        post.getContent(),
                        communityView ? ShouldIBuyAuthorResponse.community(post.getAuthor())
                                : ShouldIBuyAuthorResponse.from(post.getAuthor()),
                        products.getOrDefault(post.getId(), List.of()).stream()
                                .sorted(Comparator.comparingInt(ShouldIBuyProduct::getSortOrder))
                                .map(ShouldIBuyProductResponse::from)
                                .toList(),
                        post.getVoteCount(),
                        post.getBuyCount(),
                        post.getNotBuyCount(),
                        MyVoteResponse.from(myVotes.get(post.getId())),
                        post.isAuthor(viewerId),
                        ShouldIBuyState.of(post, now),
                        post.getClosesAt(),
                        commentCounts.getOrDefault(post.getId(), 0L),
                        DecisionOutcome.from(post.getDecision()),
                        post.getPurchasedProduct() == null ? null : post.getPurchasedProduct().getId(),
                        post.getClosingMessage(),
                        Boolean.TRUE.equals(post.getCommunityPublic())))
                .toList();
    }
}
