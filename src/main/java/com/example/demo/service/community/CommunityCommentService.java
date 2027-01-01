package com.example.demo.service.community;

import com.example.demo.dto.community.CommunityAuthorResponse;
import com.example.demo.dto.community.CommunityCommentCreateRequest;
import com.example.demo.dto.community.CommunityCommentListResponse;
import com.example.demo.dto.community.CommunityCommentMentionResponse;
import com.example.demo.dto.community.CommunityCommentResponse;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityCommentImage;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.community.CommunityCommentRepository;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.report.ReportVisibility;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 커뮤니티 댓글 · 답글.
 * <ul>
 *     <li>조회 · 작성은 글을 볼 수 있는 사람만 (없거나 삭제된 글, 신고로 숨겨진 남의 글은 404).</li>
 *     <li>작성은 커뮤니티 닉네임을 설정한 회원만 (없으면 409 P003). 답글에 답글을 달면 화면 깊이(1단계)를 지키려고
 *         그 답글의 최상위 댓글 아래에 저장하고 답한 답글의 작성자를 mention 으로 보여 준다 (내가 차단한 사람이면 null).</li>
 *     <li>삭제는 작성자만 (soft delete). 답글이 남아 있으면 "삭제된 댓글" 자리표시로 보이고, 답글이 모두 사라지면 자리표시도 사라진다.</li>
 *     <li>신고가 {@link ReportVisibility#HIDE_THRESHOLD} 건 이상 쌓인 댓글은 작성자 본인이 아니면 숨긴다.
 *         답글이 보이면 자리표시(isHidden)로 남긴다.</li>
 *     <li>내가 차단한 사람의 댓글은 나에게만 안 보인다. 답글이면 빠지고, 보이는 답글이 달린 댓글이면 자리표시(blocked)로 남긴다.
 *         차단한 사람의 글은 404 (CommunityPostReader).</li>
 * </ul>
 * 조회는 댓글 수와 상관없이 쿼리 수가 일정하다 (글 · 글 신고 수 · 차단 / 댓글+작성자 / 사진 / 댓글 신고 / 차단 / 댓글 수).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CommunityCommentService {

    private final CommunityCommentRepository commentRepository;
    private final MemberRepository memberRepository;
    private final CommunityPostReader postReader;
    private final CommunityAssembler assembler;
    private final ReportVisibility reportVisibility;
    private final MemberBlockRepository blockRepository;
    private final Clock clock;

    /** 오래된 순, 답글은 부모의 replies 안에. */
    @Transactional(readOnly = true)
    public CommunityCommentListResponse getComments(Long postId, Long viewerId) {
        CommunityPost post = postReader.getVisiblePost(postId, viewerId);
        List<CommunityComment> comments = commentRepository.findAllByPostId(postId);
        ViewContext context = loadContext(post, comments, viewerId);

        // 삭제된 부모는 결과에 없지만 답글의 parent id 로 자리를 잡는다 (id 오름차순 = 오래된 순)
        Map<Long, CommunityComment> topLevel = new LinkedHashMap<>();
        Map<Long, List<CommunityComment>> repliesByParent = new LinkedHashMap<>();
        for (CommunityComment comment : comments) {
            if (comment.isReply()) {
                repliesByParent.computeIfAbsent(comment.getParent().getId(), id -> new ArrayList<>()).add(comment);
            } else {
                topLevel.put(comment.getId(), comment);
            }
        }
        List<Long> parentIds = new ArrayList<>(topLevel.keySet());
        repliesByParent.keySet().stream().filter(id -> !topLevel.containsKey(id)).forEach(parentIds::add);
        parentIds.sort(null);

        List<CommunityCommentResponse> responses = new ArrayList<>();
        for (Long parentId : parentIds) {
            List<CommunityCommentResponse> replies = repliesByParent.getOrDefault(parentId, List.of()).stream()
                    .filter(context::canSee)
                    .filter(reply -> !context.isBlocked(reply))
                    .map(reply -> context.toResponse(reply, List.of()))
                    .toList();
            CommunityComment parent = topLevel.get(parentId);
            if (parent == null) {
                if (!replies.isEmpty()) {
                    responses.add(CommunityCommentResponse.deleted(parentId, replies));
                }
            } else if (context.isBlocked(parent)) {
                if (!replies.isEmpty()) {
                    responses.add(CommunityCommentResponse.blocked(parentId, parent.getCreatedAt(), replies));
                }
            } else if (context.canSee(parent)) {
                responses.add(context.toResponse(parent, replies));
            } else if (!replies.isEmpty()) {
                responses.add(CommunityCommentResponse.hidden(parentId, parent.getCreatedAt(), replies));
            }
        }
        return new CommunityCommentListResponse(assembler.commentCount(postId, viewerId), responses);
    }

    /**
     * 댓글 / 답글 작성. parentId 가 답글이면 그 답글의 최상위 댓글 아래에 저장하고 답글 작성자를 멘션으로 남긴다.
     * 다른 글 · 삭제된 댓글, 부모가 삭제된 답글에 다는 답글은 400.
     */
    public CommunityCommentResponse create(Long postId, Long memberId, CommunityCommentCreateRequest request) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (!member.hasCommunityNickname()) {
            throw new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        }
        CommunityPost post = postReader.getVisiblePost(postId, memberId);
        CommunityComment target = request.parentId() == null ? null
                : commentRepository.findById(request.parentId())
                        .filter(candidate -> candidate.getPost().getId().equals(postId))
                        .orElseThrow(() -> new BusinessException(CommunityErrorCode.INVALID_PARENT_COMMENT));
        CommunityComment parent = target;
        Member mentioned = null;
        if (target != null && target.isReply()) {
            // 삭제된 댓글은 findById 에서 빠진다: 부모가 삭제된 답글에는 (삭제된 댓글에 답글을 못 다는 것과 같이) 달 수 없다
            parent = commentRepository.findById(target.getParent().getId())
                    .orElseThrow(() -> new BusinessException(CommunityErrorCode.INVALID_PARENT_COMMENT));
            mentioned = target.getMember();
        }

        CommunityComment comment;
        try {
            comment = commentRepository.save(CommunityComment.create(post, parent, mentioned, member,
                    request.content(), request.imageUrlsOrEmpty()));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, e.getMessage());
        }
        List<String> imageUrls = comment.getImages().stream().map(CommunityCommentImage::getImageUrl).toList();
        return new ViewContext(post.getAuthor().getId(), memberId, Map.of(comment.getId(), imageUrls), Set.of(),
                Set.of())
                .toResponse(comment, List.of());
    }

    /** 본인 댓글만 삭제. 답글이 남아 있으면 목록에서 "삭제된 댓글" 자리표시로 보인다. */
    public void delete(Long postId, Long commentId, Long memberId) {
        CommunityComment comment = commentRepository.findWithPostById(commentId)
                .filter(found -> found.getPost().getId().equals(postId))
                .orElseThrow(() -> new BusinessException(CommunityErrorCode.COMMENT_NOT_FOUND));
        if (!comment.isWriter(memberId)) {
            throw new BusinessException(CommunityErrorCode.NOT_COMMENT_WRITER);
        }
        comment.delete(LocalDateTime.now(clock));
    }

    private ViewContext loadContext(CommunityPost post, List<CommunityComment> comments, Long viewerId) {
        if (comments.isEmpty()) {
            return new ViewContext(post.getAuthor().getId(), viewerId, Map.of(), Set.of(), Set.of());
        }
        List<Long> commentIds = comments.stream().map(CommunityComment::getId).toList();
        Map<Long, List<String>> images = commentRepository.findImagesByCommentIds(commentIds).stream()
                .collect(Collectors.groupingBy(image -> image.getComment().getId(),
                        Collectors.mapping(CommunityCommentImage::getImageUrl, Collectors.toList())));
        Set<Long> reported = reportVisibility.reportedIds(ReportTargetType.COMMUNITY_COMMENT, commentIds);
        Set<Long> memberIds = new java.util.HashSet<>();
        for (CommunityComment comment : comments) {
            memberIds.add(comment.getMember().getId());
            if (comment.getMentionedMember() != null) {
                memberIds.add(comment.getMentionedMember().getId());
            }
        }
        Set<Long> blocked = blockRepository.findBlockedIdsAmong(viewerId, memberIds);
        return new ViewContext(post.getAuthor().getId(), viewerId, images, reported, blocked);
    }

    /** 한 사람(viewer)이 한 글의 댓글을 볼 때 필요한 정보 */
    private record ViewContext(
            Long postAuthorId,
            Long viewerId,
            Map<Long, List<String>> images,
            Set<Long> reportedIds,
            Set<Long> blockedMemberIds
    ) {

        /** 내가 차단한 사람이 쓴 댓글 */
        boolean isBlocked(CommunityComment comment) {
            return blockedMemberIds.contains(comment.getMember().getId());
        }

        /** 신고가 쌓인 댓글은 작성자 본인만 본다. */
        boolean canSee(CommunityComment comment) {
            return !reportedIds.contains(comment.getId()) || comment.isWriter(viewerId);
        }

        /** 답한 사람 ("@커뮤니티 닉네임"). 내가 차단한 사람이면 null */
        private CommunityCommentMentionResponse mentionOf(CommunityComment comment) {
            Member mentioned = comment.getMentionedMember();
            if (mentioned == null || blockedMemberIds.contains(mentioned.getId())) {
                return null;
            }
            return new CommunityCommentMentionResponse(mentioned.getId(), mentioned.displayCommunityNickname());
        }

        CommunityCommentResponse toResponse(CommunityComment comment, List<CommunityCommentResponse> replies) {
            Long writerId = comment.getMember().getId();
            return new CommunityCommentResponse(
                    comment.getId(),
                    CommunityAuthorResponse.from(comment.getMember()),
                    mentionOf(comment),
                    writerId.equals(postAuthorId),
                    writerId.equals(viewerId),
                    false,
                    false,
                    false,
                    comment.getContent(),
                    images.getOrDefault(comment.getId(), List.of()),
                    comment.getCreatedAt(),
                    replies);
        }
    }
}
