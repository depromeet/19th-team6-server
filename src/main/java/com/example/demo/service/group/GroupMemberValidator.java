package com.example.demo.service.group;

import com.example.demo.entity.group.GroupMember;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.group.GroupRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 그룹 멤버 검사. 그룹 안의 기능(채팅, 살까말까 공유, 일일 소비 등)은 모두 이 컴포넌트로 멤버인지 확인한다.
 * 그룹이 없으면 404(G001), 있지만 멤버가 아니면 403(G002).
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GroupMemberValidator {

    private final GroupMemberRepository groupMemberRepository;
    private final GroupRoomRepository groupRoomRepository;

    /** 멤버면 GroupMember(그룹 포함)를 돌려준다. */
    public GroupMember getMembership(Long groupId, Long memberId) {
        return groupMemberRepository.findByGroupIdAndMemberId(groupId, memberId)
                .orElseThrow(() -> new BusinessException(groupRoomRepository.existsById(groupId)
                        ? GroupErrorCode.NOT_GROUP_MEMBER
                        : GroupErrorCode.GROUP_NOT_FOUND));
    }

    public void validateMember(Long groupId, Long memberId) {
        getMembership(groupId, memberId);
    }
}
