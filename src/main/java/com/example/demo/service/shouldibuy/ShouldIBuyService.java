package com.example.demo.service.shouldibuy;

import static com.example.demo.service.shouldibuy.EntityGuard.guard;

import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.GroupShouldIBuyFilter;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDetailResponse;
import com.example.demo.dto.community.CommunityCursor;
import com.example.demo.dto.community.CommunityFeedItemType;
import com.example.demo.dto.shouldibuy.ShouldIBuyGroupResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyHistoryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyListResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyResultBannerResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductUpdateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyUpdateRequest;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyStatus;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import com.example.demo.entity.shouldibuy.VoteType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.group.GroupRoomRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyVoteRepository;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.GroupMemberValidator;
import com.example.demo.service.group.event.ShouldIBuyUpdatedEvent;
import com.example.demo.service.shouldibuy.ShouldIBuyAccessValidator.ShouldIBuyAccess;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 살까말까 작성 · 조회 · 투표 · 결정.
 * <ul>
 *     <li>접근: 작성자, 글이 올라온 그룹의 현재 멤버, 또는 커뮤니티 공개 글이면 로그인한 누구나. 아니면 403.
 *         커뮤니티에서 보는 사람(작성자 · 멤버가 아님)에게는 작성자를 커뮤니티 닉네임으로, 그룹 정보는 숨겨서 보여 주고,
 *         투표하려면 커뮤니티 닉네임이 필요하다 (없으면 409 P003).</li>
 *     <li>그룹을 하나도 고르지 않으면 커뮤니티에는 공개해야 한다. 커뮤니티 공개는 작성자에게 커뮤니티 닉네임이 필요하다.</li>
 *     <li>투표 / 취소 / 결정 / 수정 / 삭제는 Post 를 PESSIMISTIC_WRITE 로 잠그고 검사한 뒤 처리한다.</li>
 *     <li>투표 / 취소 / 결정 / 수정 / 삭제로 바뀌면 공유된 그룹마다 커밋 후 SHOULD_I_BUY_UPDATED 를 실시간으로 보낸다.</li>
 *     <li>시각은 주입받은 Clock(Asia/Seoul) 기준. 엔티티 검증 예외는 {@link EntityGuard} 로 BusinessException 으로 바꾼다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShouldIBuyService {

    public static final int MAX_PAGE_SIZE = 50;

    /** 홈 결과 배너 최대 개수 */
    public static final int MAX_RESULT_BANNERS = 4;

    private final ShouldIBuyPostRepository postRepository;
    private final ShouldIBuyProductRepository productRepository;
    private final ShouldIBuyVoteRepository voteRepository;
    private final ShouldIBuyShareRepository shareRepository;
    private final GroupRoomRepository groupRoomRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChatMessageRecorder chatMessageRecorder;
    private final MemberRepository memberRepository;
    private final GroupMemberValidator groupMemberValidator;
    private final ShouldIBuyAssembler assembler;
    private final ShouldIBuyAccessValidator accessValidator;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    /** 작성. 올린 그룹마다 SHOULD_I_BUY 채팅 카드를 같은 트랜잭션에서 저장한다. 그룹 없이 커뮤니티에만 올릴 수 있다. */
    public ShouldIBuyDetailResponse create(Long memberId, ShouldIBuyCreateRequest request) {
        LocalDateTime now = now();
        boolean community = request.communityOrFalse();
        validatePublishTarget(request.groupIdsOrEmpty(), community);
        validateProductCount(request.type(), request.products().size());
        List<GroupRoom> groups = getMyGroups(memberId, new LinkedHashSet<>(request.groupIdsOrEmpty()));
        if (community) {
            requireCommunityNickname(memberId);
        }

        Member author = memberRepository.getReferenceById(memberId);
        ShouldIBuyPost post = postRepository.save(guard(() -> ShouldIBuyPost.builder()
                .author(author)
                .type(request.type())
                .title(request.title())
                .content(request.content())
                .closesAt(now.plus(request.duration().getDuration()))
                .build()));
        for (int i = 0; i < request.products().size(); i++) {
            ShouldIBuyProductRequest product = request.products().get(i);
            int sortOrder = i;
            productRepository.save(guard(() -> ShouldIBuyProduct.create(post, product.name(), product.price(),
                    product.linkUrl(), product.imageUrlsOrEmpty(), sortOrder)));
        }
        share(post, author, groups);
        if (community) {
            postRepository.updateCommunityPublic(post.getId(), true);
        }
        return getDetail(post.getId(), memberId);
    }

    /** 내가 쓴 글 (그룹 · 커뮤니티 공개 모두, 최신순 커서). 커서는 커뮤니티 목록과 같은 형식이다. */
    @Transactional(readOnly = true)
    public ShouldIBuyHistoryResponse getMyHistory(Long memberId, String cursor, int size) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "size 는 1~" + MAX_PAGE_SIZE + " 사이로 보내 주세요.");
        }
        CommunityCursor after = CommunityCursor.decode(cursor);
        List<ShouldIBuyPost> posts = postRepository.findAuthorPage(memberId, after.createdAt(),
                after.shouldIBuyIdLimit(), PageRequest.of(0, size + 1));
        boolean hasNext = posts.size() > size;
        List<ShouldIBuyPost> items = hasNext ? posts.subList(0, size) : posts;
        String nextCursor = null;
        if (hasNext) {
            ShouldIBuyPost last = items.get(items.size() - 1);
            nextCursor = CommunityCursor.encode(last.getCreatedAt(), CommunityFeedItemType.SHOULD_I_BUY, last.getId());
        }
        return new ShouldIBuyHistoryResponse(assembler.toSummaries(items, memberId, now()), hasNext, nextCursor);
    }

    /** 그룹 탭 / 내 글 탭의 투표 중인 글을 한 번에 준다. */
    @Transactional(readOnly = true)
    public ShouldIBuyListResponse getList(Long memberId) {
        LocalDateTime now = now();
        long groupCount = postRepository.countVotingInMyGroups(memberId, ShouldIBuyStatus.OPEN, now);
        long mineCount = postRepository.countMyVoting(memberId, ShouldIBuyStatus.OPEN, now);
        List<ShouldIBuyPost> groupPosts = postRepository.findVotingInMyGroups(memberId, ShouldIBuyStatus.OPEN, now);
        List<ShouldIBuyPost> minePosts = postRepository.findMyVoting(memberId, ShouldIBuyStatus.OPEN, now);
        return new ShouldIBuyListResponse(groupCount, mineCount,
                assembler.toSummaries(groupPosts, memberId, now),
                assembler.toSummaries(minePosts, memberId, now));
    }

    /** 마감 시간이 지났는데 결정하지 않은 내 글 */
    @Transactional(readOnly = true)
    public List<ShouldIBuySummaryResponse> getPendingDecisions(Long memberId) {
        LocalDateTime now = now();
        return assembler.toSummaries(postRepository.findPendingDecisions(memberId, ShouldIBuyStatus.OPEN, now),
                memberId, now);
    }

    /**
     * 홈 결과 배너: 투표는 마감됐는데 결정(샀어요 / 안 샀어요)을 아직 안 남긴 내 글, 최근 마감순 최대 {@link #MAX_RESULT_BANNERS}개.
     * 결정하거나 삭제하면 바로 빠진다. "새 고민 올리기" 배너는 앱이 붙인다. 그룹 탭 · 내 고민 탭이 같은 목록을 쓴다.
     */
    @Transactional(readOnly = true)
    public List<ShouldIBuyResultBannerResponse> getResultBanners(Long memberId) {
        return postRepository.findRecentPendingDecisions(memberId, ShouldIBuyStatus.OPEN, now(),
                        PageRequest.of(0, MAX_RESULT_BANNERS)).stream()
                .map(ShouldIBuyResultBannerResponse::from)
                .toList();
    }

    /** 커뮤니티에서 보는 사람에게는 작성자를 커뮤니티 닉네임으로 보여 주고 공유 그룹은 비운다. */
    @Transactional(readOnly = true)
    public ShouldIBuyDetailResponse getDetail(Long postId, Long memberId) {
        ShouldIBuyAccess access = accessValidator.getAccess(postId, memberId);
        ShouldIBuyPost post = access.post();
        boolean communityView = access.viewer().isCommunity();
        ShouldIBuySummaryResponse summary = assembler.toSummaries(List.of(post), memberId, now(), communityView)
                .get(0);
        if (communityView) {
            return new ShouldIBuyDetailResponse(summary, List.of());
        }
        List<ShouldIBuyGroupResponse> groups = shareRepository
                .findSharedGroupsVisibleTo(postId, post.getAuthor().getId(), memberId).stream()
                .map(ShouldIBuyGroupResponse::from)
                .toList();
        return new ShouldIBuyDetailResponse(summary, groups);
    }

    /** 그룹에 올라온 글 (멤버만) */
    @Transactional(readOnly = true)
    public List<ShouldIBuySummaryResponse> getGroupList(Long groupId, Long memberId, GroupShouldIBuyFilter filter) {
        groupMemberValidator.validateMember(groupId, memberId);
        LocalDateTime now = now();
        boolean filterDecision = filter == GroupShouldIBuyFilter.BOUGHT || filter == GroupShouldIBuyFilter.NOT_BOUGHT;
        ShouldIBuyDecision decision = filter == GroupShouldIBuyFilter.NOT_BOUGHT
                ? ShouldIBuyDecision.NOT_BUY : ShouldIBuyDecision.BUY;
        List<ShouldIBuyPost> posts = postRepository.findInGroup(groupId, filterDecision, decision,
                filter == GroupShouldIBuyFilter.OPEN, filter == GroupShouldIBuyFilter.CLOSED,
                ShouldIBuyStatus.OPEN, now);
        return assembler.toSummaries(posts, memberId, now);
    }

    /**
     * 수정 (작성자만, 결정 전만). 요청은 수정 후의 전체 값이다.
     * 투표가 있으면 상품명 · 가격 · 사진 · 공개 그룹 · 커뮤니티 공개가 기존 값과 같아야 하고(다르면 409),
     * 제목 · 내용 · 링크만 바뀐다. 그룹을 모두 빼면 커뮤니티에는 공개해야 한다.
     * 공개 그룹은 작성자가 지금 속한 그룹의 공유만 대상으로 한다 (나간 그룹의 공유는 그대로 둔다).
     */
    public ShouldIBuyDetailResponse update(Long postId, Long memberId, ShouldIBuyUpdateRequest request) {
        ShouldIBuyPost post = getLockedPostForAuthor(postId, memberId);
        if (post.isClosed()) {
            throw new BusinessException(ShouldIBuyErrorCode.ALREADY_DECIDED);
        }
        Map<Long, ShouldIBuyProduct> products = productRepository.findAllWithImagesByPostIdIn(List.of(postId))
                .stream()
                .collect(Collectors.toMap(ShouldIBuyProduct::getId, Function.identity()));
        Set<Long> requestedProductIds = request.products().stream()
                .map(ShouldIBuyProductUpdateRequest::productId)
                .collect(Collectors.toSet());
        if (requestedProductIds.size() != request.products().size() || !requestedProductIds.equals(products.keySet())) {
            throw new BusinessException(ShouldIBuyErrorCode.INVALID_PRODUCT, "상품은 기존 상품 전부를 productId 로 보내 주세요.");
        }

        List<ShouldIBuyShare> shares = shareRepository.findAllByShouldIBuyPostId(postId);
        Set<Long> myGroupIds = new HashSet<>(groupMemberRepository.findGroupIdsOfMember(memberId,
                shares.stream().map(share -> share.getGroup().getId()).toList()));
        List<ShouldIBuyShare> editableShares = shares.stream()
                .filter(share -> myGroupIds.contains(share.getGroup().getId()))
                .toList();
        Set<Long> currentGroupIds = editableShares.stream()
                .map(share -> share.getGroup().getId())
                .collect(Collectors.toSet());
        Set<Long> requestedGroupIds = new LinkedHashSet<>(request.groupIdsOrEmpty());
        boolean currentCommunity = Boolean.TRUE.equals(post.getCommunityPublic());
        boolean community = request.communityOr(currentCommunity);
        boolean communityChanged = community != currentCommunity;
        validatePublishTarget(requestedGroupIds, community);

        // 수정 전 공유 그룹 전부 (빠지는 그룹 · 작성자가 나간 그룹 포함) + 새로 추가되는 그룹
        Set<Long> notifyGroupIds = shares.stream().map(share -> share.getGroup().getId())
                .collect(Collectors.toCollection(HashSet::new));
        if (post.hasVotes()) {
            validateLockedFieldsUnchanged(request, products, currentGroupIds, requestedGroupIds);
            if (communityChanged) {
                throw new BusinessException(ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
            }
            guard(() -> post.updateText(request.title(), request.content()));
            for (ShouldIBuyProductUpdateRequest item : request.products()) {
                guard(() -> products.get(item.productId()).updateLink(item.linkUrl()));
            }
            publishUpdated(postId, notifyGroupIds);
            return getDetail(postId, memberId);
        }

        if (communityChanged && community) {
            requireCommunityNickname(memberId);
        }
        guard(() -> post.updateText(request.title(), request.content()));
        for (ShouldIBuyProductUpdateRequest item : request.products()) {
            guard(() -> products.get(item.productId())
                    .update(item.name(), item.price(), item.linkUrl(), item.imageUrlsOrEmpty()));
        }
        Set<Long> addedGroupIds = new LinkedHashSet<>(requestedGroupIds);
        addedGroupIds.removeAll(currentGroupIds);
        List<GroupRoom> addedGroups = getMyGroups(memberId, addedGroupIds);
        editableShares.stream()
                .filter(share -> !requestedGroupIds.contains(share.getGroup().getId()))
                .forEach(shareRepository::delete);
        share(post, post.getAuthor(), addedGroups);
        if (communityChanged) {
            postRepository.updateCommunityPublic(postId, community);
        }
        addedGroups.forEach(group -> notifyGroupIds.add(group.getId()));
        publishUpdated(postId, notifyGroupIds);
        return getDetail(postId, memberId);
    }

    /** 삭제 (작성자만). 글이 올라온 모든 방에서 보이지 않게 된다. */
    public void delete(Long postId, Long memberId) {
        ShouldIBuyPost post = getLockedPostForAuthor(postId, memberId);
        // 삭제 후에는 @SQLRestriction 때문에 공유 조회에서 빠지므로 먼저 구한다
        List<Long> groupIds = shareRepository.findGroupIdsByPostId(postId);
        post.delete(now());
        publishUpdated(postId, groupIds);
    }

    /** 투표 또는 재투표. 같은 값으로 다시 보내면 아무것도 바뀌지 않는다. */
    public ShouldIBuyDetailResponse vote(Long postId, Long memberId, VoteRequest request) {
        LocalDateTime now = now();
        ShouldIBuyPost post = getLockedPostForVoter(postId, memberId, now, true);
        VoteType voteType = null;
        ShouldIBuyProduct product = null;
        if (post.isChoice()) {
            if (request.type() != VoteChoice.PRODUCT || request.productId() == null) {
                throw new BusinessException(ShouldIBuyErrorCode.VOTE_TYPE_MISMATCH, "'뭐 살까'는 상품을 골라 투표해 주세요.");
            }
            product = getProductOf(post, request.productId());
        } else {
            if (request.type() == VoteChoice.PRODUCT) {
                throw new BusinessException(ShouldIBuyErrorCode.VOTE_TYPE_MISMATCH, "'살까 말까'는 사 / 사지마로 투표해 주세요.");
            }
            voteType = VoteType.valueOf(request.type().name());
        }

        VoteCounts counts = new VoteCounts();
        Optional<ShouldIBuyVote> existing = voteRepository.findByShouldIBuyPostIdAndMemberId(postId, memberId);
        if (existing.isEmpty()) {
            Member member = memberRepository.getReferenceById(memberId);
            VoteType type = voteType;
            ShouldIBuyProduct choice = product;
            voteRepository.save(guard(() -> post.isChoice()
                    ? ShouldIBuyVote.choice(post, member, choice, now)
                    : ShouldIBuyVote.buyOrNot(post, member, type, now)));
            counts.add(voteType, product, 1);
            counts.total = 1;
            publishUpdated(postId);
        } else {
            ShouldIBuyVote vote = existing.get();
            VoteType oldType = vote.getVoteType();
            ShouldIBuyProduct oldProduct = vote.getProduct();
            VoteType type = voteType;
            ShouldIBuyProduct choice = product;
            boolean changed = guard(() -> post.isChoice() ? vote.change(choice, now) : vote.change(type, now));
            if (changed) {
                counts.add(oldType, oldProduct, -1);
                counts.add(voteType, product, 1);
                publishUpdated(postId);
            }
        }
        counts.apply(postId);
        return getDetail(postId, memberId);
    }

    /** 투표 취소. 투표하지 않았으면 아무것도 하지 않는다. */
    public ShouldIBuyDetailResponse cancelVote(Long postId, Long memberId) {
        ShouldIBuyPost post = getLockedPostForVoter(postId, memberId, now(), false);
        voteRepository.findByShouldIBuyPostIdAndMemberId(post.getId(), memberId).ifPresent(vote -> {
            VoteCounts counts = new VoteCounts();
            counts.add(vote.getVoteType(), vote.getProduct(), -1);
            counts.total = -1;
            voteRepository.delete(vote);
            counts.apply(postId);
            publishUpdated(postId);
        });
        return getDetail(postId, memberId);
    }

    /**
     * 결정 (작성자만). 투표 중이어도 바로 마감한다. 이미 결정했으면 409.
     * BOUGHT: '뭐 살까'는 productId 필수, '살까 말까'는 생략하면 그 상품. NOT_BOUGHT: productId 를 보내지 않는다.
     */
    public ShouldIBuyDetailResponse decide(Long postId, Long memberId, DecisionRequest request) {
        ShouldIBuyPost post = getLockedPostForAuthor(postId, memberId);
        if (post.isClosed()) {
            throw new BusinessException(ShouldIBuyErrorCode.ALREADY_DECIDED);
        }
        ShouldIBuyProduct purchased = null;
        if (request.outcome() == DecisionOutcome.BOUGHT) {
            if (request.productId() != null) {
                purchased = getProductOf(post, request.productId());
            } else if (post.isChoice()) {
                throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "어떤 상품을 샀는지 골라 주세요.");
            } else {
                purchased = productRepository.findAllWithImagesByPostIdIn(List.of(postId)).stream()
                        .findFirst()
                        .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.INVALID_PRODUCT));
            }
        } else if (request.productId() != null) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "안 샀으면 상품을 고르지 않아요.");
        }
        ShouldIBuyProduct product = purchased;
        guard(() -> post.close(request.outcome().toDecision(), product, request.message(), now()));
        publishUpdated(postId);
        return getDetail(postId, memberId);
    }

    // ---- 실시간 ----

    /** 지금 공유된 모든 그룹에 커밋 후 SHOULD_I_BUY_UPDATED */
    private void publishUpdated(Long postId) {
        publishUpdated(postId, shareRepository.findGroupIdsByPostId(postId));
    }

    private void publishUpdated(Long postId, Collection<Long> groupIds) {
        if (!groupIds.isEmpty()) {
            eventPublisher.publishEvent(new ShouldIBuyUpdatedEvent(postId, Set.copyOf(groupIds)));
        }
    }

    // ---- 검사 ----

    private void validateAccess(ShouldIBuyPost post, Long memberId) {
        accessValidator.validateAccess(post, memberId);
    }

    private ShouldIBuyPost getLockedPost(Long postId) {
        return postRepository.findByIdForUpdate(postId)
                .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND));
    }

    private ShouldIBuyPost getLockedPostForAuthor(Long postId, Long memberId) {
        ShouldIBuyPost post = getLockedPost(postId);
        if (!post.isAuthor(memberId)) {
            validateAccess(post, memberId);
            throw new BusinessException(ShouldIBuyErrorCode.NOT_AUTHOR);
        }
        return post;
    }

    /**
     * 투표 / 취소 가능 여부: 접근 가능, 작성자 아님, 결정 전이고 마감 시간 전.
     * requireNickname 이면 커뮤니티 사용자(멤버 아님)는 커뮤니티 닉네임이 있어야 한다.
     */
    private ShouldIBuyPost getLockedPostForVoter(Long postId, Long memberId, LocalDateTime now,
                                                 boolean requireNickname) {
        ShouldIBuyPost post = getLockedPost(postId);
        ShouldIBuyViewer viewer = accessValidator.validateAccess(post, memberId);
        if (post.isAuthor(memberId)) {
            throw new BusinessException(ShouldIBuyErrorCode.AUTHOR_CANNOT_VOTE);
        }
        if (post.isClosed() || post.isExpired(now)) {
            throw new BusinessException(ShouldIBuyErrorCode.VOTE_CLOSED);
        }
        if (requireNickname && viewer.isCommunity()) {
            requireCommunityNickname(memberId);
        }
        return post;
    }

    private void requireCommunityNickname(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (!member.hasCommunityNickname()) {
            throw new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        }
    }

    /** 그룹을 하나도 고르지 않으면 커뮤니티에는 공개해야 한다 (DTO 도 검사하지만 서비스에서도 막는다). */
    private static void validatePublishTarget(Collection<Long> groupIds, boolean community) {
        if (groupIds.isEmpty() && !community) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "올릴 그룹을 고르거나 커뮤니티에 공개해 주세요.");
        }
    }

    private ShouldIBuyProduct getProductOf(ShouldIBuyPost post, Long productId) {
        return productRepository.findById(productId)
                .filter(product -> product.belongsTo(post))
                .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.INVALID_PRODUCT));
    }

    private static void validateProductCount(ShouldIBuyType type, int count) {
        int expected = type == ShouldIBuyType.CHOICE
                ? ShouldIBuyProduct.CHOICE_PRODUCT_COUNT : ShouldIBuyProduct.BUY_OR_NOT_PRODUCT_COUNT;
        if (count != expected) {
            throw new BusinessException(ShouldIBuyErrorCode.INVALID_PRODUCT_COUNT);
        }
    }

    private static void validateLockedFieldsUnchanged(ShouldIBuyUpdateRequest request,
                                                      Map<Long, ShouldIBuyProduct> products,
                                                      Set<Long> currentGroupIds, Set<Long> requestedGroupIds) {
        for (ShouldIBuyProductUpdateRequest item : request.products()) {
            ShouldIBuyProduct product = products.get(item.productId());
            boolean changed = !Objects.equals(product.getName(), item.name())
                    || product.getPrice() != item.price()
                    || !ShouldIBuyProductResponse.imageUrlsOf(product).equals(item.imageUrlsOrEmpty());
            if (changed) {
                throw new BusinessException(ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
            }
        }
        if (!currentGroupIds.equals(requestedGroupIds)) {
            throw new BusinessException(ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
        }
    }

    /** groupIds 가 모두 내 그룹이어야 한다 (없는 그룹 포함 하나라도 아니면 403). */
    private List<GroupRoom> getMyGroups(Long memberId, Collection<Long> groupIds) {
        if (groupIds.isEmpty()) {
            return List.of();
        }
        Set<Long> mine = new HashSet<>(groupMemberRepository.findGroupIdsOfMember(memberId, groupIds));
        if (!mine.containsAll(groupIds)) {
            throw new BusinessException(ShouldIBuyErrorCode.NOT_MY_GROUP);
        }
        Map<Long, GroupRoom> groups = groupRoomRepository.findAllById(groupIds).stream()
                .collect(Collectors.toMap(GroupRoom::getId, Function.identity()));
        return groupIds.stream().map(groups::get).toList();
    }

    private void share(ShouldIBuyPost post, Member author, List<GroupRoom> groups) {
        for (GroupRoom group : groups) {
            shareRepository.save(ShouldIBuyShare.create(post, group));
            chatMessageRecorder.record(ChatMessage.shareShouldIBuyPost(group, author, post));
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** 투표 수 캐시 변화량. 모아서 Post / 상품별로 한 번씩 UPDATE 한다. */
    private final class VoteCounts {
        private int total;
        private int buy;
        private int notBuy;
        private final Map<Long, Integer> products = new HashMap<>();

        void add(VoteType voteType, ShouldIBuyProduct product, int delta) {
            if (product != null) {
                products.merge(product.getId(), delta, Integer::sum);
            } else if (voteType == VoteType.BUY) {
                buy += delta;
            } else if (voteType == VoteType.NOT_BUY) {
                notBuy += delta;
            }
        }

        void apply(Long postId) {
            if (total != 0 || buy != 0 || notBuy != 0) {
                postRepository.addVoteCounts(postId, total, buy, notBuy);
            }
            products.forEach((productId, delta) -> {
                if (delta != 0) {
                    productRepository.addVoteCount(productId, delta);
                }
            });
        }
    }
}
