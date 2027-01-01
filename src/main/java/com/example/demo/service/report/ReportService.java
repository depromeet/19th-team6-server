package com.example.demo.service.report;

import com.example.demo.dto.report.ReportRequest;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.report.Report;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.exception.report.ReportErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.community.CommunityCommentRepository;
import com.example.demo.repository.community.CommunityPostRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.report.ReportRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyCommentRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 신고.
 * <ul>
 *     <li>없거나 삭제된 대상, 볼 수 없는 살까말까 글 · 댓글(작성자 · 공유 그룹 멤버 · 커뮤니티 공개가 아님)은 404(R001).</li>
 *     <li>내 글 · 댓글은 400(R002), 같은 대상을 다시 신고하면 409(R003). 동시에 두 번 와도 유니크 제약으로 하나만 남는다.</li>
 *     <li>신고가 {@link ReportVisibility#HIDE_THRESHOLD} 건 이상 쌓이면 커뮤니티 목록 · 상세 · 댓글 목록에서 숨긴다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReportService {

    private final ReportRepository reportRepository;
    private final MemberRepository memberRepository;
    private final CommunityPostRepository communityPostRepository;
    private final CommunityCommentRepository communityCommentRepository;
    private final ShouldIBuyPostRepository shouldIBuyPostRepository;
    private final ShouldIBuyCommentRepository shouldIBuyCommentRepository;
    private final ShouldIBuyShareRepository shareRepository;

    public void report(Long reporterId, ReportRequest request) {
        Long authorId = findAuthorId(request, reporterId);
        if (authorId.equals(reporterId)) {
            throw new BusinessException(ReportErrorCode.CANNOT_REPORT_OWN);
        }
        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(reporterId, request.targetType(),
                request.targetId())) {
            throw new BusinessException(ReportErrorCode.ALREADY_REPORTED);
        }
        try {
            reportRepository.saveAndFlush(Report.create(memberRepository.getReferenceById(reporterId),
                    request.targetType(), request.targetId(), request.reason()));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ReportErrorCode.ALREADY_REPORTED);
        }
    }

    /** 신고할 수 있는 대상의 작성자 id. 없거나 볼 수 없으면 404. */
    private Long findAuthorId(ReportRequest request, Long reporterId) {
        Long targetId = request.targetId();
        return switch (request.targetType()) {
            case COMMUNITY_POST -> communityPostRepository.findWithAuthorById(targetId)
                    .map(CommunityPost::getAuthor)
                    .orElseThrow(ReportService::notFound)
                    .getId();
            case COMMUNITY_COMMENT -> communityCommentRepository.findWithPostById(targetId)
                    .map(CommunityComment::getMember)
                    .orElseThrow(ReportService::notFound)
                    .getId();
            case SHOULD_I_BUY -> getVisibleShouldIBuy(targetId, reporterId).getAuthor().getId();
            case SHOULD_I_BUY_COMMENT -> {
                // 작성자가 탈퇴한 자리표시 댓글은 신고할 대상이 없다
                ShouldIBuyComment comment = shouldIBuyCommentRepository.findById(targetId)
                        .filter(found -> !found.getMember().isWithdrawn())
                        .orElseThrow(ReportService::notFound);
                getVisibleShouldIBuy(comment.getShouldIBuyPost().getId(), reporterId);
                yield comment.getMember().getId();
            }
        };
    }

    private ShouldIBuyPost getVisibleShouldIBuy(Long postId, Long reporterId) {
        ShouldIBuyPost post = shouldIBuyPostRepository.findWithAuthorById(postId)
                .orElseThrow(ReportService::notFound);
        boolean visible = post.isAuthor(reporterId)
                || Boolean.TRUE.equals(post.getCommunityPublic())
                || shareRepository.existsMemberAccess(postId, reporterId);
        if (!visible) {
            throw notFound();
        }
        return post;
    }

    private static BusinessException notFound() {
        return new BusinessException(ReportErrorCode.REPORT_TARGET_NOT_FOUND);
    }
}
