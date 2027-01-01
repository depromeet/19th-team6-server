package com.example.demo.service.community;

import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.community.CommunityPostRepository;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.service.report.ReportVisibility;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 글 조회 공통: 없거나 삭제된 글, 신고로 숨겨진 남의 글, 내가 차단한 사람의 글은 404(P001). 작성자는 fetch join 해서 가져온다. */
@Component
@RequiredArgsConstructor
class CommunityPostReader {

    private final CommunityPostRepository postRepository;
    private final ReportVisibility reportVisibility;
    private final MemberBlockRepository blockRepository;

    CommunityPost getPost(Long postId) {
        return postRepository.findWithAuthorById(postId)
                .orElseThrow(() -> new BusinessException(CommunityErrorCode.POST_NOT_FOUND));
    }

    CommunityPost getVisiblePost(Long postId, Long viewerId) {
        CommunityPost post = getPost(postId);
        Long authorId = post.getAuthor().getId();
        if (reportVisibility.isHidden(ReportTargetType.COMMUNITY_POST, postId, authorId, viewerId)
                || (!authorId.equals(viewerId) && blockRepository.existsByBlockerIdAndBlockedId(viewerId, authorId))) {
            throw new BusinessException(CommunityErrorCode.POST_NOT_FOUND);
        }
        return post;
    }
}
