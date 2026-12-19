package com.example.demo.service.group;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.dto.group.GroupDetailResponse;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupMemberResponse;
import com.example.demo.dto.group.GroupSettingsRequest;
import com.example.demo.dto.group.GroupSettingsResponse;
import com.example.demo.dto.group.GroupSummaryResponse;
import com.example.demo.dto.group.GroupUpdateRequest;
import com.example.demo.dto.group.LastMessageResponse;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.group.ChatMessageRepository;
import com.example.demo.repository.group.GroupCount;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.group.GroupRoomRepository;
import com.example.demo.repository.group.MyGroupRow;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class GroupService {

    /** 초대코드 중복 시 다시 만드는 최대 횟수 (경우의 수 26^4 * 10^4 ≈ 45억이라 사실상 1번에 끝난다) */
    static final int MAX_INVITE_CODE_ATTEMPTS = 10;

    private final GroupRoomRepository groupRoomRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatMessageRecorder chatMessageRecorder;
    private final ChatMessageAssembler chatMessageAssembler;
    private final ShouldIBuyShareRepository shouldIBuyShareRepository;
    private final MemberRepository memberRepository;
    private final GroupMemberValidator groupMemberValidator;
    private final InviteCodeGenerator inviteCodeGenerator;
    private final Clock clock;

    /** 방을 만들고 만든 사람을 자동으로 가입시킨다. */
    public GroupDetailResponse create(Long memberId, GroupCreateRequest request) {
        GroupRoom group = groupRoomRepository.save(
                GroupRoom.create(request.name().strip(), request.thumbnailUrl(), newInviteCode()));
        Member member = memberRepository.getReferenceById(memberId);
        GroupMember groupMember = groupMemberRepository.save(GroupMember.create(group, member));
        ChatMessage message = chatMessageRecorder.record(ChatMessage.groupCreated(group, member));
        groupMember.read(message.getId());
        return getDetail(groupMember, memberId);
    }

    /**
     * 초대코드로 입장. 이미 멤버면 409. 동시에 두 번 요청하면 (group_id, member_id) 유니크 제약으로 하나만 성공하고 나머지는 409.
     * 입장 메시지까지를 읽은 것으로 맞춰서 들어오기 전 대화는 안 읽은 수에 넣지 않는다.
     */
    public GroupDetailResponse join(Long memberId, String inviteCode) {
        String code = InviteCodeGenerator.normalize(inviteCode);
        if (!InviteCodeGenerator.isValidFormat(code)) {
            throw new BusinessException(GroupErrorCode.INVITE_CODE_NOT_FOUND);
        }
        GroupRoom group = groupRoomRepository.findByInviteCode(code)
                .orElseThrow(() -> new BusinessException(GroupErrorCode.INVITE_CODE_NOT_FOUND));
        if (groupMemberRepository.existsByGroupIdAndMemberId(group.getId(), memberId)) {
            throw new BusinessException(GroupErrorCode.ALREADY_GROUP_MEMBER);
        }

        Member member = memberRepository.getReferenceById(memberId);
        GroupMember groupMember;
        try {
            groupMember = groupMemberRepository.saveAndFlush(GroupMember.create(group, member));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(GroupErrorCode.ALREADY_GROUP_MEMBER);
        }
        ChatMessage message = chatMessageRecorder.record(ChatMessage.memberJoined(group, member));
        groupMember.read(message.getId());
        return getDetail(groupMember, memberId);
    }

    /**
     * 내 그룹 목록 (마지막 메시지 최신순). 그룹 수와 상관없이 쿼리 수가 일정하다:
     * 그룹 + 인원 수 + 마지막 메시지 id / 마지막 메시지(보낸 사람 포함) / 안 읽은 수 / 투표 중인 그룹
     * (+ 마지막 메시지에 소비 공유 · 살까말까 카드가 있으면 미리보기용으로 종류별 1번).
     */
    @Transactional(readOnly = true)
    public List<GroupSummaryResponse> getGroups(Long memberId, GroupFilter filter) {
        List<MyGroupRow> rows = groupMemberRepository.findMyGroups(memberId);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> groupIds = rows.stream().map(MyGroupRow::groupId).toList();
        List<Long> lastMessageIds = rows.stream().map(MyGroupRow::lastMessageId).filter(Objects::nonNull).toList();

        Map<Long, ChatMessage> lastMessages = lastMessageIds.isEmpty() ? Map.of()
                : chatMessageRepository.findAllByIdIn(lastMessageIds).stream()
                        .collect(Collectors.toMap(ChatMessage::getId, Function.identity()));
        Map<Long, Long> unreadCounts = chatMessageRepository.countUnreadByMemberId(memberId).stream()
                .collect(Collectors.toMap(GroupCount::groupId, GroupCount::count));
        Map<Long, String> previews = chatMessageAssembler.previews(List.copyOf(lastMessages.values()));
        Set<Long> openVoteGroupIds = new HashSet<>(
                shouldIBuyShareRepository.findGroupIdsWithOpenVote(groupIds, LocalDateTime.now(clock)));

        return rows.stream()
                .sorted(Comparator.comparing(MyGroupRow::lastMessageId, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MyGroupRow::groupId, Comparator.reverseOrder()))
                .map(row -> {
                    ChatMessage last = row.lastMessageId() == null ? null : lastMessages.get(row.lastMessageId());
                    return new GroupSummaryResponse(row.groupId(), row.name(), row.thumbnailUrl(), row.memberCount(),
                            last == null ? null : LastMessageResponse.of(last, previews.get(last.getId())),
                            unreadCounts.getOrDefault(row.groupId(), 0L),
                            openVoteGroupIds.contains(row.groupId()));
                })
                .filter(group -> switch (filter) {
                    case ALL -> true;
                    case VOTING -> group.hasOpenVote();
                    case UNREAD -> group.unreadCount() > 0;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupDetailResponse getDetail(Long groupId, Long memberId) {
        return getDetail(groupMemberValidator.getMembership(groupId, memberId), memberId);
    }

    /** 이름 · 썸네일 변경 (멤버 누구나). thumbnailUrl 이 null 이면 기본 썸네일로 되돌린다. */
    public GroupDetailResponse update(Long groupId, Long memberId, GroupUpdateRequest request) {
        GroupMember groupMember = groupMemberValidator.getMembership(groupId, memberId);
        groupMember.getGroup().update(request.name().strip(), request.thumbnailUrl());
        return getDetail(groupMember, memberId);
    }

    /** 보낸 값만 바꾼다. */
    public GroupSettingsResponse updateSettings(Long groupId, Long memberId, GroupSettingsRequest request) {
        GroupMember groupMember = groupMemberValidator.getMembership(groupId, memberId);
        if (request.notificationEnabled() != null) {
            groupMember.changeNotification(request.notificationEnabled());
        }
        if (request.dailyShareEnabled() != null) {
            groupMember.changeDailyShare(request.dailyShareEnabled());
        }
        return GroupSettingsResponse.from(groupMember);
    }

    /**
     * 나가기. 멤버 행을 지우고 퇴장 메시지를 남긴다. 내가 보낸 메시지와 올린 글은 그대로 둔다.
     * 다시 들어오면 새 멤버 행이 만들어지고 설정은 기본값으로 돌아간다. 마지막 멤버가 나가도 방은 지우지 않는다.
     */
    public void leave(Long groupId, Long memberId) {
        GroupMember groupMember = groupMemberValidator.getMembership(groupId, memberId);
        GroupRoom group = groupMember.getGroup();
        groupMemberRepository.delete(groupMember);
        chatMessageRecorder.record(ChatMessage.memberLeft(group, memberRepository.getReferenceById(memberId)));
    }

    private GroupDetailResponse getDetail(GroupMember me, Long memberId) {
        GroupRoom group = me.getGroup();
        List<GroupMemberResponse> members = groupMemberRepository.findAllWithMemberByGroupId(group.getId()).stream()
                .map(groupMember -> GroupMemberResponse.of(groupMember, memberId))
                .sorted(Comparator.comparing(GroupMemberResponse::isMe).reversed())
                .toList();
        return new GroupDetailResponse(group.getId(), group.getName(), group.getThumbnailUrl(), group.getInviteCode(),
                members.size(), members, GroupSettingsResponse.from(me));
    }

    /** 이미 쓰고 있는 코드면 다시 만든다. */
    private String newInviteCode() {
        for (int i = 0; i < MAX_INVITE_CODE_ATTEMPTS; i++) {
            String code = inviteCodeGenerator.generate();
            if (!groupRoomRepository.existsByInviteCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("초대코드를 만들지 못했습니다.");
    }
}
