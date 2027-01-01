package com.example.demo.service.member;

import com.example.demo.dto.member.BlockedMemberResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.MemberBlock;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberBlockRepository;
import com.example.demo.repository.member.MemberRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 커뮤니티 사용자 차단. 차단한 사람의 커뮤니티 글 · 댓글이 나에게만 안 보이고(한쪽 방향), 상대에게는 알리지 않는다.
 * 그룹(살까말까 공유 · 댓글 · 채팅)에는 영향이 없다. 실제로 걸러 내는 곳은 커뮤니티 목록 쿼리 · 상세 · 댓글 조회다.
 * 차단 · 해제는 멱등이다. 탈퇴하면 한 것 · 당한 것 모두 지운다 (MemberDataCleaner).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BlockService {

    private final MemberBlockRepository blockRepository;
    private final MemberRepository memberRepository;

    /**
     * 차단 (멱등). 자기 자신이면 400, 없거나 탈퇴한 회원이면 404, 이미 차단했으면 그대로.
     * 동시에 두 번 와도 유니크 제약으로 하나만 남고 충돌한 쪽도 성공으로 본다 (북마크와 같은 방식으로 트랜잭션 없이 저장).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void block(Long blockerId, Long blockedId) {
        if (blockerId.equals(blockedId)) {
            throw new BusinessException(MemberErrorCode.CANNOT_BLOCK_SELF);
        }
        Member blocked = memberRepository.findById(blockedId)
                .filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (blockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            return;
        }
        try {
            blockRepository.saveAndFlush(MemberBlock.create(memberRepository.getReferenceById(blockerId), blocked));
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 차단했다
        }
    }

    /** 차단 해제 (멱등). 차단하지 않은 사람이어도 성공이다. */
    public void unblock(Long blockerId, Long blockedId) {
        blockRepository.deleteByBlockerIdAndBlockedId(blockerId, blockedId);
    }

    /** 내가 차단한 사람 (최근 차단 순) */
    @Transactional(readOnly = true)
    public List<BlockedMemberResponse> getBlocks(Long blockerId) {
        return blockRepository.findAllWithBlockedByBlockerId(blockerId).stream()
                .map(BlockedMemberResponse::from)
                .toList();
    }

    /** blocker 가 blocked 를 차단했는지 (알림 등에서 차단한 사람의 활동을 거를 때 쓴다) */
    @Transactional(readOnly = true)
    public boolean isBlocked(Long blockerId, Long blockedId) {
        return blockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId);
    }
}
