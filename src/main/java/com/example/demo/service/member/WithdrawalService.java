package com.example.demo.service.member;

import com.example.demo.client.s3.ImageProperties;
import com.example.demo.dto.member.WithdrawalRequest;
import com.example.demo.dto.member.WithdrawalSummaryResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.shouldibuy.VoteType;
import com.example.demo.entity.withdrawal.WithdrawalReason;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.shouldibuy.MyVoteRow;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyVoteRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import com.example.demo.repository.withdrawal.MemberDataCleaner;
import com.example.demo.repository.withdrawal.WithdrawalReasonRepository;
import com.example.demo.service.group.GroupService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 탈퇴. 회원 행은 남는 채팅 · 댓글 자리표시가 참조해서 지우지 않고 익명화하고({@link Member#withdraw}),
 * 개인 데이터와 작성한 콘텐츠는 {@link MemberDataCleaner} 로 지운다. 내가 올린 S3 사진은 커밋 후
 * {@link WithdrawnImagesCleaner} 가 지운다. 탈퇴 후 기존 access token 은 JWT 필터에서 401.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class WithdrawalService {

    private final MemberRepository memberRepository;
    private final TransactionRepository transactionRepository;
    private final ShouldIBuyPostRepository shouldIBuyPostRepository;
    private final ShouldIBuyProductRepository shouldIBuyProductRepository;
    private final ShouldIBuyVoteRepository shouldIBuyVoteRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final GroupService groupService;
    private final MemberDataCleaner memberDataCleaner;
    private final WithdrawalReasonRepository withdrawalReasonRepository;
    private final ImageProperties imageProperties;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional(readOnly = true)
    public WithdrawalSummaryResponse getSummary(Long memberId) {
        getActiveMember(memberId);
        return new WithdrawalSummaryResponse(transactionRepository.countByMemberId(memberId),
                shouldIBuyPostRepository.countByAuthorId(memberId));
    }

    /**
     * 1. 속한 그룹을 모두 나간다 (나가기 로직 그대로, 퇴장 메시지가 남고 보낸 메시지는 남는다).
     * 2. 다른 사람 글에 한 내 투표만큼 투표 수 캐시를 줄인다.
     * 3. 지울 사진의 S3 키를 모은다 (지우기 전에).
     * 4. 가계부 · 살까말까 · 커뮤니티 글 · 댓글 · 채팅 내용 · 신고 · 약관 동의 · 알림 설정 · refresh token 등을 지운다.
     * 5. 회원 행을 익명화하고 탈퇴 사유를 회원과 연결 없이 저장한다.
     * 6. 커밋되면 모은 키로 S3 사진을 지운다 (실패해도 탈퇴는 그대로 성공).
     */
    public void withdraw(Long memberId, WithdrawalRequest request) {
        getActiveMember(memberId);
        LocalDateTime now = LocalDateTime.now(clock);

        for (Long groupId : groupMemberRepository.findGroupIdsByMemberId(memberId)) {
            groupService.leave(groupId, memberId);
        }
        subtractMyVotes(memberId);
        List<String> imageKeys = myImageKeys(memberId);
        memberDataCleaner.deleteAllOf(memberId, now);

        // 위 단계에서 영속성 컨텍스트가 비워져서 다시 읽는다
        getActiveMember(memberId).withdraw(now);
        withdrawalReasonRepository.save(WithdrawalReason.create(request.reasonsOrEmpty(), request.content()));
        if (!imageKeys.isEmpty()) {
            eventPublisher.publishEvent(new WithdrawnImagesEvent(imageKeys));
        }
    }

    /**
     * 우리 버킷에 내가 올린 사진의 키. 키는 {용도}/{회원 id}/... 라서, 다른 회원이 올린 사진 주소를 내 글에 쓴 경우는
     * 그 회원의 사진이 지워지지 않게 뺀다. 외부 주소(소셜 프로필 등)도 뺀다.
     */
    private List<String> myImageKeys(Long memberId) {
        if (!imageProperties.uploadEnabled()) {
            return List.of();
        }
        String owner = "/" + memberId + "/";
        return memberDataCleaner.findImageUrlsOf(memberId).stream()
                .map(imageProperties::keyOf)
                .filter(Objects::nonNull)
                .filter(key -> {
                    int slash = key.indexOf('/');
                    return slash > 0 && key.startsWith(owner, slash);
                })
                .distinct()
                .toList();
    }

    /** 글마다 전체 · 사 · 사지마, 상품마다 투표 수를 한 번씩 줄인다 (투표 취소와 같은 캐시 갱신). */
    private void subtractMyVotes(Long memberId) {
        List<MyVoteRow> votes = shouldIBuyVoteRepository.findVoteRowsByMemberId(memberId);
        Map<Long, List<MyVoteRow>> byPost = votes.stream().collect(Collectors.groupingBy(MyVoteRow::postId));
        byPost.forEach((postId, rows) -> {
            int buy = (int) rows.stream().filter(row -> row.voteType() == VoteType.BUY).count();
            int notBuy = (int) rows.stream().filter(row -> row.voteType() == VoteType.NOT_BUY).count();
            shouldIBuyPostRepository.addVoteCounts(postId, -rows.size(), -buy, -notBuy);
        });
        votes.stream()
                .map(MyVoteRow::productId)
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(productId -> productId, Collectors.counting()))
                .forEach((productId, count) -> shouldIBuyProductRepository.addVoteCount(productId, -count.intValue()));
    }

    private Member getActiveMember(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
    }
}
