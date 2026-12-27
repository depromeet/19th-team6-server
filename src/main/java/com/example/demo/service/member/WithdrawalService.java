package com.example.demo.service.member;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 탈퇴. 회원 행은 커뮤니티 글 · 댓글 · 채팅이 참조해서 지우지 않고 익명화하고({@link Member#withdraw}),
 * 개인 데이터는 {@link MemberDataCleaner} 로 물리 삭제한다. 탈퇴 후 기존 access token 은 JWT 필터에서 401.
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
     * 3. 가계부 · 살까말까 · 투표 · 북마크 · 알림 설정 · refresh token 을 지운다.
     * 4. 회원 행을 익명화하고 탈퇴 사유를 회원과 연결 없이 저장한다.
     */
    public void withdraw(Long memberId, WithdrawalRequest request) {
        getActiveMember(memberId);

        for (Long groupId : groupMemberRepository.findGroupIdsByMemberId(memberId)) {
            groupService.leave(groupId, memberId);
        }
        subtractMyVotes(memberId);
        memberDataCleaner.deleteAllOf(memberId);

        // 위 단계에서 영속성 컨텍스트가 비워져서 다시 읽는다
        getActiveMember(memberId).withdraw(LocalDateTime.now(clock));
        withdrawalReasonRepository.save(WithdrawalReason.create(request.reasonsOrEmpty(), request.content()));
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
