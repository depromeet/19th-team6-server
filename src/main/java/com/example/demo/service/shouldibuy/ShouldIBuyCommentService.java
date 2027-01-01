package com.example.demo.service.shouldibuy;

import static com.example.demo.service.shouldibuy.EntityGuard.guard;

import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentListResponse;
import com.example.demo.dto.shouldibuy.CommentMentionResponse;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.dto.shouldibuy.MyVoteResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyAuthorResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyGroupResponse;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyCommentImage;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.shouldibuy.MemberGroupRow;
import com.example.demo.repository.shouldibuy.ShouldIBuyCommentRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyVoteRepository;
import com.example.demo.service.shouldibuy.ShouldIBuyAccessValidator.ShouldIBuyAccess;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 살까말까 댓글 · 답글.
 * <ul>
 *     <li>조회 · 작성은 글에 접근할 수 있는 사람(작성자, 공유 그룹의 현재 멤버, 커뮤니티 공개 글이면 누구나)만.
 *         마감된 글에도 쓸 수 있다. 커뮤니티 사용자(멤버 아님)가 쓰려면 커뮤니티 닉네임이 필요하다 (없으면 409 P003).</li>
 *     <li>작성자 표시: 커뮤니티 사용자가 보면 모든 댓글 작성자를 커뮤니티 닉네임으로 보여 준다.
 *         작성자 · 멤버가 보면 글 작성자와 공유 그룹에 속한 사람은 원래 닉네임, 그 밖(커뮤니티) 사람은 커뮤니티 닉네임.</li>
 *     <li>MEMBERS_ONLY 댓글은 댓글 작성자, 글 작성자, 이 글의 공유 그룹 중 댓글 작성자와 함께 속한 그룹이 있는 사람만 본다.
 *         못 보는 사람에게는 isPrivate=true 로 내용을 비우고, 그 댓글의 답글도 똑같이 가린다.</li>
 *     <li>작성할 때 작성자의 현재 투표를 스냅샷으로 저장하고, 지금 투표와 다르면 voteChanged 로 표시한다.</li>
 *     <li>작성자가 탈퇴한 댓글은 다른 사람의 답글이 달린 것만 남아 있고(탈퇴할 때 내용을 비운다), deleted 자리표시로 보여 준다.
 *         답글은 그대로 보이고, 보이는 답글이 없으면 목록에서 뺀다. 자리표시는 댓글 수에 넣지 않고 답글을 달 수 없다.</li>
 *     <li>커뮤니티 사용자로 볼 때 내가 차단한 사람의 댓글은 나에게만 안 보인다: 답글이면 빠지고, 보이는 답글이 달린 댓글은
 *         blocked 자리표시로 남기며 댓글 수에서도 뺀다. 작성자 · 그룹 멤버로 볼 때는 차단과 상관없이 그대로다.</li>
 *     <li>답글에 답글을 달면 화면 깊이(1단계)를 지키려고 그 답글의 최상위 댓글 아래에 저장하고, 답한 답글의 작성자를
 *         mention 으로 보여 준다 (닉네임은 작성자와 같은 규칙, 커뮤니티로 볼 때 내가 차단한 사람이면 null).</li>
 * </ul>
 * 조회는 댓글 수와 상관없이 쿼리 수가 일정하다 (글 · 접근 검사 / 댓글+작성자 / 사진 / 현재 투표 / 그룹 / 차단(커뮤니티로 볼 때)).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShouldIBuyCommentService {

    private final ShouldIBuyCommentRepository commentRepository;
    private final ShouldIBuyVoteRepository voteRepository;
    private final ShouldIBuyShareRepository shareRepository;
    private final MemberRepository memberRepository;
    private final ShouldIBuyAccessValidator accessValidator;
    private final MemberBlockRepository blockRepository;
    private final Clock clock;

    /** 오래된 순, 답글은 부모의 replies 안에. */
    @Transactional(readOnly = true)
    public CommentListResponse getComments(Long postId, Long viewerId) {
        ShouldIBuyAccess access = accessValidator.getAccess(postId, viewerId);
        ShouldIBuyPost post = access.post();
        List<ShouldIBuyComment> comments = commentRepository.findAllVisibleByPostId(postId);
        ViewContext context = loadContext(post, comments, viewerId, access.viewer().isCommunity());

        Map<Long, List<ShouldIBuyComment>> repliesByParent = new LinkedHashMap<>();
        List<ShouldIBuyComment> topLevel = new ArrayList<>();
        for (ShouldIBuyComment comment : comments) {
            if (comment.isReply()) {
                repliesByParent.computeIfAbsent(comment.getParent().getId(), id -> new ArrayList<>()).add(comment);
            } else {
                topLevel.add(comment);
            }
        }

        List<CommentResponse> responses = new ArrayList<>();
        for (ShouldIBuyComment parent : topLevel) {
            boolean parentIsPrivate = !context.canSee(parent);
            List<CommentResponse> replies = repliesByParent.getOrDefault(parent.getId(), List.of()).stream()
                    .filter(reply -> !context.isBlocked(reply))
                    .map(reply -> context.toResponse(reply, parentIsPrivate || !context.canSee(reply), List.of()))
                    .toList();
            boolean placeholder = isWithdrawnPlaceholder(parent) || context.isBlocked(parent);
            if (!placeholder || !replies.isEmpty()) {
                responses.add(context.toResponse(parent, parentIsPrivate, replies));
            }
        }
        long commentCount = comments.stream()
                .filter(comment -> !isWithdrawnPlaceholder(comment) && !context.isBlocked(comment))
                .count();
        return new CommentListResponse(commentCount, responses);
    }

    /**
     * 댓글 / 답글 작성. parentId 가 답글이면 그 답글의 최상위 댓글 아래에 저장하고 답글 작성자를 멘션으로 남긴다.
     * 다른 글의 댓글, 탈퇴 자리표시, 부모가 삭제된 답글에 다는 답글은 400.
     */
    public CommentResponse create(Long postId, Long memberId, CommentCreateRequest request) {
        ShouldIBuyAccess access = accessValidator.getAccess(postId, memberId);
        ShouldIBuyPost post = access.post();
        boolean communityView = access.viewer().isCommunity();
        if (communityView && !memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND))
                .hasCommunityNickname()) {
            throw new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        }
        ShouldIBuyComment target = request.parentId() == null ? null
                : commentRepository.findById(request.parentId())
                        .filter(candidate -> candidate.getShouldIBuyPost().getId().equals(postId))
                        .filter(candidate -> !isWithdrawnPlaceholder(candidate))
                        .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.INVALID_PARENT_COMMENT));
        ShouldIBuyComment parent = target;
        Member mentioned = null;
        if (target != null && target.isReply()) {
            // 부모가 삭제된 답글은 목록에서 숨겨져 있으므로 답글을 달 수 없다 (삭제된 댓글은 findById 에서 빠진다)
            parent = commentRepository.findById(target.getParent().getId())
                    .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.INVALID_PARENT_COMMENT));
            mentioned = target.getMember();
        }
        ShouldIBuyComment topLevelParent = parent;
        Member mentionedMember = mentioned;
        ShouldIBuyVote currentVote = voteRepository.findByShouldIBuyPostIdAndMemberId(postId, memberId).orElse(null);
        Member member = memberRepository.getReferenceById(memberId);

        ShouldIBuyComment comment = commentRepository.save(guard(() -> ShouldIBuyComment.create(post, topLevelParent,
                mentionedMember, member, request.content(), request.visibility(),
                currentVote == null ? null : currentVote.getVoteType(),
                currentVote == null ? null : currentVote.getProduct(),
                request.imageUrlsOrEmpty())));
        ViewContext context = loadContext(post, List.of(comment), memberId, communityView);
        return context.toResponse(comment, false, List.of());
    }

    /** 본인 댓글만 삭제. 부모를 지우면 답글도 목록과 댓글 수에서 빠진다. */
    public void delete(Long postId, Long commentId, Long memberId) {
        ShouldIBuyComment comment = commentRepository.findById(commentId)
                .filter(found -> found.getShouldIBuyPost().getId().equals(postId))
                .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.COMMENT_NOT_FOUND));
        if (!comment.isWriter(memberId)) {
            throw new BusinessException(ShouldIBuyErrorCode.NOT_COMMENT_WRITER);
        }
        comment.delete(LocalDateTime.now(clock));
    }

    private ViewContext loadContext(ShouldIBuyPost post, List<ShouldIBuyComment> comments, Long viewerId,
                                    boolean communityView) {
        if (comments.isEmpty()) {
            return new ViewContext(post.getAuthor().getId(), viewerId, communityView, Map.of(), Map.of(), Map.of(),
                    Set.of(), Set.of());
        }
        List<Long> commentIds = comments.stream().map(ShouldIBuyComment::getId).toList();
        Set<Long> writerIds = comments.stream().map(comment -> comment.getMember().getId()).collect(Collectors.toSet());
        Set<Long> mentionedIds = comments.stream()
                .map(ShouldIBuyComment::getMentionedMember)
                .filter(java.util.Objects::nonNull)
                .map(Member::getId)
                .collect(Collectors.toSet());
        Set<Long> memberIds = new HashSet<>(writerIds);
        memberIds.addAll(mentionedIds);
        memberIds.add(viewerId);

        Map<Long, List<String>> images = commentRepository.findImagesByCommentIds(commentIds).stream()
                .collect(Collectors.groupingBy(image -> image.getComment().getId(),
                        Collectors.mapping(ShouldIBuyCommentImage::getImageUrl, Collectors.toList())));
        Map<Long, MyVoteResponse> currentVotes = voteRepository
                .findAllByShouldIBuyPostIdAndMemberIdIn(post.getId(), writerIds).stream()
                .collect(Collectors.toMap(vote -> vote.getMember().getId(), MyVoteResponse::from));
        Map<Long, List<MemberGroupRow>> groupsByMember = shareRepository
                .findMemberGroupsInShares(post.getId(), memberIds).stream()
                .collect(Collectors.groupingBy(MemberGroupRow::memberId));
        Set<Long> viewerGroupIds = groupsByMember.getOrDefault(viewerId, List.of()).stream()
                .map(MemberGroupRow::groupId)
                .collect(Collectors.toSet());
        // 차단은 커뮤니티로 볼 때만 적용한다 (그룹 멤버 · 작성자로 볼 때는 그대로)
        Set<Long> blockTargets = new HashSet<>(writerIds);
        blockTargets.addAll(mentionedIds);
        Set<Long> blockedMemberIds = communityView ? blockRepository.findBlockedIdsAmong(viewerId, blockTargets)
                : Set.of();
        return new ViewContext(post.getAuthor().getId(), viewerId, communityView, images, currentVotes,
                groupsByMember, viewerGroupIds, blockedMemberIds);
    }

    /** 작성자가 탈퇴한 댓글 (남의 답글이 달려서 내용만 비우고 남겨 둔 자리표시) */
    private static boolean isWithdrawnPlaceholder(ShouldIBuyComment comment) {
        return comment.getMember().isWithdrawn();
    }

    private static MyVoteResponse snapshotOf(ShouldIBuyComment comment) {
        if (comment.getVotedProduct() != null) {
            return new MyVoteResponse(VoteChoice.PRODUCT, comment.getVotedProduct().getId());
        }
        if (comment.getVotedType() != null) {
            return new MyVoteResponse(VoteChoice.valueOf(comment.getVotedType().name()), null);
        }
        return null;
    }

    /** 한 사람(viewer)이 한 글의 댓글을 볼 때 필요한 정보 */
    private record ViewContext(
            Long postAuthorId,
            Long viewerId,
            boolean communityView,
            Map<Long, List<String>> images,
            Map<Long, MyVoteResponse> currentVotes,
            Map<Long, List<MemberGroupRow>> groupsByMember,
            Set<Long> viewerGroupIds,
            Set<Long> blockedMemberIds
    ) {

        /** 커뮤니티로 볼 때 내가 차단한 사람이 쓴 댓글 */
        boolean isBlocked(ShouldIBuyComment comment) {
            return blockedMemberIds.contains(comment.getMember().getId());
        }

        /** MEMBERS_ONLY: 댓글 작성자, 글 작성자, 공유 그룹 중 댓글 작성자와 함께 속한 그룹이 있는 사람만 */
        boolean canSee(ShouldIBuyComment comment) {
            if (comment.getVisibility() == CommentVisibility.ALL) {
                return true;
            }
            Long writerId = comment.getMember().getId();
            if (viewerId.equals(writerId) || viewerId.equals(postAuthorId)) {
                return true;
            }
            return writerGroups(writerId).stream().anyMatch(row -> viewerGroupIds.contains(row.groupId()));
        }

        CommentResponse toResponse(ShouldIBuyComment comment, boolean isPrivate, List<CommentResponse> replies) {
            Long writerId = comment.getMember().getId();
            boolean isMine = viewerId.equals(writerId);
            if (isBlocked(comment)) {
                return new CommentResponse(comment.getId(), null, null, false, false, List.of(), null, false,
                        comment.getVisibility(), false, false, true, null, List.of(), comment.getCreatedAt(), replies);
            }
            if (isPrivate) {
                return new CommentResponse(comment.getId(), null, null, false, isMine, List.of(), null, false,
                        comment.getVisibility(), true, false, false, null, List.of(), comment.getCreatedAt(), replies);
            }
            if (isWithdrawnPlaceholder(comment)) {
                return new CommentResponse(comment.getId(), ShouldIBuyAuthorResponse.from(comment.getMember()), null,
                        false, false, List.of(), null, false, comment.getVisibility(), false, true, false, null, List.of(),
                        comment.getCreatedAt(), replies);
            }
            MyVoteResponse snapshot = snapshotOf(comment);
            boolean voteChanged = snapshot != null && !snapshot.equals(currentVotes.get(writerId));
            return new CommentResponse(
                    comment.getId(),
                    showsGroupNickname(writerId) ? ShouldIBuyAuthorResponse.from(comment.getMember())
                            : ShouldIBuyAuthorResponse.community(comment.getMember()),
                    mentionOf(comment),
                    writerId.equals(postAuthorId),
                    isMine,
                    visibleGroups(writerId),
                    snapshot,
                    voteChanged,
                    comment.getVisibility(),
                    false,
                    false,
                    false,
                    comment.getContent(),
                    images.getOrDefault(comment.getId(), List.of()),
                    comment.getCreatedAt(),
                    replies);
        }

        /** 답한 사람 ("@닉네임"). 작성자와 같은 닉네임 규칙, 커뮤니티로 볼 때 내가 차단한 사람이면 null */
        private CommentMentionResponse mentionOf(ShouldIBuyComment comment) {
            Member mentioned = comment.getMentionedMember();
            if (mentioned == null || blockedMemberIds.contains(mentioned.getId())) {
                return null;
            }
            return new CommentMentionResponse(mentioned.getId(), showsGroupNickname(mentioned.getId())
                    ? mentioned.displayNickname() : mentioned.displayCommunityNickname());
        }

        /** 원래 닉네임으로 보여 줄지: 커뮤니티 사용자가 아닌 사람이 보고, 작성자가 글 작성자이거나 공유 그룹에 속할 때 */
        private boolean showsGroupNickname(Long writerId) {
            return !communityView && (writerId.equals(postAuthorId) || !writerGroups(writerId).isEmpty());
        }

        /** 글이 올라온 그룹 ∩ 댓글 작성자의 그룹. 글 작성자가 아니면 내가 속한 그룹으로 한 번 더 좁힌다. */
        private List<ShouldIBuyGroupResponse> visibleGroups(Long writerId) {
            boolean viewerIsPostAuthor = viewerId.equals(postAuthorId);
            return writerGroups(writerId).stream()
                    .filter(row -> viewerIsPostAuthor || viewerGroupIds.contains(row.groupId()))
                    .map(row -> new ShouldIBuyGroupResponse(row.groupId(), row.name(), row.thumbnailUrl()))
                    .toList();
        }

        private List<MemberGroupRow> writerGroups(Long writerId) {
            return groupsByMember.getOrDefault(writerId, Collections.emptyList());
        }
    }
}
