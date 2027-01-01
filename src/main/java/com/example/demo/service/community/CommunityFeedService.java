package com.example.demo.service.community;

import com.example.demo.dto.community.CommunityCursor;
import com.example.demo.dto.community.CommunityFeedItemResponse;
import com.example.demo.dto.community.CommunityFeedItemType;
import com.example.demo.dto.community.CommunityFeedResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.dto.community.CommunityShouldIBuySummaryResponse;
import com.example.demo.entity.community.CommunityBookmark;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.community.CommunityBookmarkRepository;
import com.example.demo.repository.community.CommunityPostRepository;
import com.example.demo.repository.community.CommentedPostRow;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.service.report.ReportVisibility;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 커뮤니티 피드 · 검색 · 내 글 · 내 북마크. 모두 커서 페이지네이션이고 size+1 개를 읽어 다음 페이지 여부를 안다.
 * <p>
 * 피드는 일반 글과 커뮤니티에 공개된 살까말까를 섞는다. 두 테이블에서 각각 커서 다음 size+1 개를 읽어 합친 뒤
 * (createdAt 내림차순 → 같은 시각이면 POST, SHOULD_I_BUY 순 → id 내림차순)으로 정렬해 앞의 size 개를 준다.
 * 페이지 크기와 상관없이 쿼리 수가 일정하다 (글 / 살까말까 각 1번 + 조립 각 2번).
 * <p>
 * 신고가 {@link ReportVisibility#HIDE_THRESHOLD} 건 이상 쌓인 글 · 살까말까는 작성자 본인이 아니면 목록에서 빠진다.
 * 내가 차단한 사람의 글 · 살까말까도 피드 · 검색 · 북마크 · 내가 댓글 단 글에서 빠진다 (목록 쿼리에서 바로 거른다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommunityFeedService {

    public static final int MAX_PAGE_SIZE = 50;
    public static final int MIN_SEARCH_LENGTH = 2;

    private static final Comparator<FeedEntry> FEED_ORDER = Comparator
            .comparing(FeedEntry::createdAt, Comparator.reverseOrder())
            .thenComparing(FeedEntry::type)
            .thenComparing(FeedEntry::id, Comparator.reverseOrder());

    private final CommunityPostRepository postRepository;
    private final CommunityBookmarkRepository bookmarkRepository;
    private final ShouldIBuyPostRepository shouldIBuyPostRepository;
    private final CommunityAssembler assembler;
    private final Clock clock;

    public CommunityFeedResponse getFeed(Long viewerId, CommunityFeedTab tab, String cursor, int size) {
        Pageable page = page(size);
        CommunityCursor after = CommunityCursor.decode(cursor);

        List<FeedEntry> entries = new ArrayList<>();
        if (tab.includesPosts()) {
            CommunityTopic topic = tab.topic();
            List<CommunityPost> posts = postRepository.findFeedPage(viewerId, ReportVisibility.HIDE_THRESHOLD,
                    topic != null,
                    topic != null ? topic : CommunityTopic.FREE, after.createdAt(), after.postIdLimit(), page);
            assembler.toPostSummaries(posts, viewerId).forEach(post -> entries.add(new FeedEntry(post.createdAt(),
                    CommunityFeedItemType.POST, post.id(), CommunityFeedItemResponse.of(post))));
        }
        if (tab.includesShouldIBuys()) {
            ShouldIBuyType type = tab.shouldIBuyType();
            List<ShouldIBuyPost> posts = shouldIBuyPostRepository.findCommunityFeedPage(viewerId,
                    ReportVisibility.HIDE_THRESHOLD, type != null,
                    type != null ? type : ShouldIBuyType.BUY_OR_NOT, after.createdAt(), after.shouldIBuyIdLimit(),
                    page);
            for (CommunityShouldIBuySummaryResponse post : assembler.toShouldIBuySummaries(posts, viewerId, now())) {
                entries.add(new FeedEntry(post.createdAt(), CommunityFeedItemType.SHOULD_I_BUY, post.id(),
                        CommunityFeedItemResponse.of(post)));
            }
        }
        entries.sort(FEED_ORDER);

        boolean hasNext = entries.size() > size;
        List<FeedEntry> items = hasNext ? entries.subList(0, size) : entries;
        String nextCursor = null;
        if (hasNext) {
            FeedEntry last = items.get(items.size() - 1);
            nextCursor = CommunityCursor.encode(last.createdAt(), last.type(), last.id());
        }
        return new CommunityFeedResponse(items.stream().map(FeedEntry::item).toList(), hasNext, nextCursor);
    }

    /** 제목 · 내용에 검색어가 들어간 일반 글 (앞뒤 공백 제외 2자 이상, 대소문자 무시) */
    public CommunityPostListResponse search(Long viewerId, String query, String cursor, int size) {
        String keyword = query == null ? "" : query.strip();
        if (keyword.codePointCount(0, keyword.length()) < MIN_SEARCH_LENGTH) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "검색어는 2자 이상 입력해 주세요.");
        }
        CommunityCursor after = CommunityCursor.decode(cursor);
        String pattern = "%" + escapeLike(keyword.toLowerCase(Locale.ROOT)) + "%";
        return postPage(postRepository.searchPage(viewerId, ReportVisibility.HIDE_THRESHOLD, pattern,
                after.createdAt(), after.postIdLimit(), page(size)), viewerId, size);
    }

    public CommunityPostListResponse getMyPosts(Long memberId, String cursor, int size) {
        CommunityCursor after = CommunityCursor.decode(cursor);
        return postPage(postRepository.findAuthorPage(memberId, after.createdAt(), after.postIdLimit(), page(size)),
                memberId, size);
    }

    /** 북마크한 순 (최신순). 커서는 북마크의 (createdAt, id). */
    public CommunityPostListResponse getMyBookmarks(Long memberId, String cursor, int size) {
        CommunityCursor after = CommunityCursor.decode(cursor);
        List<CommunityBookmark> bookmarks = bookmarkRepository.findMemberPage(memberId,
                ReportVisibility.HIDE_THRESHOLD, after.createdAt(),
                after.postIdLimit(), page(size));
        boolean hasNext = bookmarks.size() > size;
        List<CommunityBookmark> items = hasNext ? bookmarks.subList(0, size) : bookmarks;
        String nextCursor = null;
        if (hasNext) {
            CommunityBookmark last = items.get(items.size() - 1);
            nextCursor = CommunityCursor.encode(last.getCreatedAt(), CommunityFeedItemType.POST, last.getId());
        }
        List<CommunityPostSummaryResponse> posts = assembler.toPostSummaries(
                items.stream().map(CommunityBookmark::getPost).toList(), memberId);
        return new CommunityPostListResponse(posts, hasNext, nextCursor);
    }

    /** 내가 댓글 단 글 (내가 마지막으로 댓글 단 시각 최신순). 커서는 (마지막 댓글 시각, 글 id). */
    public CommunityPostListResponse getMyCommentedPosts(Long memberId, String cursor, int size) {
        CommunityCursor after = CommunityCursor.decode(cursor);
        List<CommentedPostRow> rows = postRepository.findCommentedPage(memberId, ReportVisibility.HIDE_THRESHOLD,
                after.createdAt(), after.postIdLimit(), page(size));
        boolean hasNext = rows.size() > size;
        List<CommentedPostRow> items = hasNext ? rows.subList(0, size) : rows;
        String nextCursor = null;
        if (hasNext) {
            CommentedPostRow last = items.get(items.size() - 1);
            nextCursor = CommunityCursor.encode(last.lastCommentedAt(), CommunityFeedItemType.POST, last.postId());
        }
        Map<Long, CommunityPost> posts = postRepository.findAllById(
                        items.stream().map(CommentedPostRow::postId).toList()).stream()
                .collect(Collectors.toMap(CommunityPost::getId, Function.identity()));
        List<CommunityPost> ordered = items.stream().map(row -> posts.get(row.postId())).toList();
        return new CommunityPostListResponse(assembler.toPostSummaries(ordered, memberId), hasNext, nextCursor);
    }

    private CommunityPostListResponse postPage(List<CommunityPost> posts, Long viewerId, int size) {
        boolean hasNext = posts.size() > size;
        List<CommunityPost> items = hasNext ? posts.subList(0, size) : posts;
        String nextCursor = null;
        if (hasNext) {
            CommunityPost last = items.get(items.size() - 1);
            nextCursor = CommunityCursor.encode(last.getCreatedAt(), CommunityFeedItemType.POST, last.getId());
        }
        return new CommunityPostListResponse(assembler.toPostSummaries(items, viewerId), hasNext, nextCursor);
    }

    /** size+1 개를 읽는다. */
    private static Pageable page(int size) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "size 는 1~" + MAX_PAGE_SIZE + " 사이로 보내 주세요.");
        }
        return PageRequest.of(0, size + 1);
    }

    /** LIKE 특수문자(\, %, _)를 글자 그대로 찾도록 이스케이프 (escape 문자는 \) */
    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private record FeedEntry(LocalDateTime createdAt, CommunityFeedItemType type, long id,
                             CommunityFeedItemResponse item) {
    }
}
