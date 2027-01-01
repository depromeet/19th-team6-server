package com.example.demo.service.community;

import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.dto.community.CommunityShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityPostImage;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyProductImage;
import com.example.demo.repository.community.CommunityCommentRepository;
import com.example.demo.repository.community.CommunityPostCount;
import com.example.demo.repository.community.CommunityPostRepository;
import com.example.demo.repository.shouldibuy.PostCount;
import com.example.demo.repository.shouldibuy.ShouldIBuyCommentRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import com.example.demo.service.report.ReportVisibility;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 커뮤니티 목록 항목 조립. 글 수와 상관없이 종류별 쿼리 2번으로 채운다.
 * 일반 글: 사진 / 댓글 수. 살까말까: 상품+사진 / 댓글 수.
 * 댓글 수는 보는 사람 기준이다: 삭제된 댓글, 신고로 숨겨진 댓글(일반 글), 보는 사람이 차단한 사람의 댓글을 뺀다.
 */
@Component
@RequiredArgsConstructor
class CommunityAssembler {

    private final CommunityPostRepository postRepository;
    private final CommunityCommentRepository commentRepository;
    private final ShouldIBuyProductRepository productRepository;
    private final ShouldIBuyCommentRepository shouldIBuyCommentRepository;

    List<CommunityPostSummaryResponse> toPostSummaries(List<CommunityPost> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
        Map<Long, List<CommunityPostImage>> images = postRepository.findImagesByPostIds(postIds).stream()
                .collect(Collectors.groupingBy(image -> image.getPost().getId()));
        Map<Long, Long> commentCounts = commentCounts(postIds, viewerId);

        return posts.stream()
                .map(post -> {
                    List<CommunityPostImage> postImages = images.getOrDefault(post.getId(), List.of());
                    return new CommunityPostSummaryResponse(
                            post.getId(),
                            post.getTopic(),
                            post.getTitle(),
                            CommunityPostSummaryResponse.preview(post.getContent()),
                            postImages.isEmpty() ? null : postImages.get(0).getImageUrl(),
                            postImages.size(),
                            commentCounts.getOrDefault(post.getId(), 0L),
                            post.getCreatedAt());
                })
                .toList();
    }

    List<CommunityShouldIBuySummaryResponse> toShouldIBuySummaries(List<ShouldIBuyPost> posts, Long viewerId,
                                                                   LocalDateTime now) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(ShouldIBuyPost::getId).toList();
        Map<Long, String> thumbnails = productRepository.findAllWithImagesByPostIdIn(postIds).stream()
                .collect(Collectors.groupingBy(product -> product.getShouldIBuyPost().getId()))
                .entrySet().stream()
                .filter(entry -> firstImage(entry.getValue()) != null)
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> firstImage(entry.getValue())));
        Map<Long, Long> commentCounts = shouldIBuyCommentRepository.countCommunityByPostIds(postIds, viewerId).stream()
                .collect(Collectors.toMap(PostCount::postId, PostCount::count));

        return posts.stream()
                .map(post -> new CommunityShouldIBuySummaryResponse(
                        post.getId(),
                        post.getType(),
                        post.getTitle(),
                        ShouldIBuyState.of(post, now),
                        thumbnails.get(post.getId()),
                        commentCounts.getOrDefault(post.getId(), 0L),
                        post.getCreatedAt()))
                .toList();
    }

    long commentCount(Long postId, Long viewerId) {
        return commentCounts(List.of(postId), viewerId).getOrDefault(postId, 0L);
    }

    private Map<Long, Long> commentCounts(List<Long> postIds, Long viewerId) {
        return commentRepository.countByPostIds(postIds, ReportVisibility.HIDE_THRESHOLD, viewerId).stream()
                .collect(Collectors.toMap(CommunityPostCount::postId, CommunityPostCount::count));
    }

    /** 상품 순서(A, B)대로 보면서 처음 나오는 사진 */
    private static String firstImage(List<ShouldIBuyProduct> products) {
        return products.stream()
                .sorted(Comparator.comparingInt(ShouldIBuyProduct::getSortOrder))
                .flatMap(product -> product.getImages().stream()
                        .sorted(Comparator.comparingInt(ShouldIBuyProductImage::getSortOrder)))
                .map(ShouldIBuyProductImage::getImageUrl)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }
}
