package com.example.demo.service.shouldibuy;

import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import com.example.demo.service.report.ReportVisibility;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 살까말까 접근 검사: 작성자, 글이 올라온 그룹의 현재 멤버, 또는 (커뮤니티 공개 글이면) 로그인한 누구나.
 * <ul>
 *     <li>커뮤니티 공개가 아닌 글을 작성자 · 멤버가 아닌 사람이 열면 403(S002).</li>
 *     <li>신고가 {@link ReportVisibility#HIDE_THRESHOLD} 건 이상 쌓인 커뮤니티 공개 글은 작성자 · 멤버가 아니면 404(S001).</li>
 *     <li>커뮤니티 사용자로 볼 때 내가 차단한 사람의 글이면 404(S001). 같은 그룹 멤버로 볼 때는 차단과 상관없이 그대로다.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class ShouldIBuyAccessValidator {

    private final ShouldIBuyPostRepository postRepository;
    private final ShouldIBuyShareRepository shareRepository;
    private final ReportVisibility reportVisibility;
    private final MemberBlockRepository blockRepository;

    /** 작성자를 fetch join 한 글과 보는 사람의 종류. 없거나 삭제됐으면 404, 접근할 수 없으면 403. */
    ShouldIBuyAccess getAccess(Long postId, Long memberId) {
        ShouldIBuyPost post = postRepository.findWithAuthorById(postId)
                .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND));
        return new ShouldIBuyAccess(post, validateAccess(post, memberId));
    }

    ShouldIBuyPost getAccessiblePost(Long postId, Long memberId) {
        return getAccess(postId, memberId).post();
    }

    ShouldIBuyViewer validateAccess(ShouldIBuyPost post, Long memberId) {
        if (post.isAuthor(memberId)) {
            return ShouldIBuyViewer.AUTHOR;
        }
        if (shareRepository.existsMemberAccess(post.getId(), memberId)) {
            return ShouldIBuyViewer.MEMBER;
        }
        if (Boolean.TRUE.equals(post.getCommunityPublic())) {
            if (reportVisibility.isHidden(ReportTargetType.SHOULD_I_BUY, post.getId(), post.getAuthor().getId(),
                    memberId) || blockRepository.existsByBlockerIdAndBlockedId(memberId, post.getAuthor().getId())) {
                throw new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
            }
            return ShouldIBuyViewer.COMMUNITY;
        }
        throw new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
    }

    record ShouldIBuyAccess(ShouldIBuyPost post, ShouldIBuyViewer viewer) {
    }
}
