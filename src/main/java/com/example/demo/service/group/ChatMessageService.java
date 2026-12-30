package com.example.demo.service.group;

import com.example.demo.dto.group.ChatMessageListResponse;
import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatSendType;
import com.example.demo.dto.group.ReadResponse;
import com.example.demo.dto.group.TransactionShareRequest;
import com.example.demo.dto.group.TransactionShareResponse;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.ChatMessageTransaction;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.group.MessageType;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionShare;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.group.ChatMessageRepository;
import com.example.demo.repository.group.ChatMessageTransactionRepository;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.group.GroupRoomRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import com.example.demo.repository.transaction.TransactionShareRepository;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 그룹 채팅 REST (전송 · 조회 · 읽음 · 소비 공유 · 월말결산 공유). 실시간 전송은 ChatEventPublisher 로 분리돼 있다.
 * <ul>
 *     <li>그룹 멤버만 이용할 수 있다 (GroupMemberValidator, 아니면 403).</li>
 *     <li>가입(재가입)한 뒤의 메시지만 보인다: 이 방에서 내가 마지막으로 들어온 시스템 메시지(GROUP_CREATED / MEMBER_JOINED)
 *         id 이상만. 입장 메시지가 없는 예전 데이터는 처음부터 보인다.</li>
 *     <li>메시지 저장은 ChatMessageRecorder 를 거쳐서 커밋 후 ChatEventPublisher 가 호출된다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ChatMessageService {

    public static final int DEFAULT_PAGE_SIZE = 50;
    public static final int MAX_PAGE_SIZE = 100;
    private static final List<MessageType> JOIN_TYPES = List.of(MessageType.GROUP_CREATED, MessageType.MEMBER_JOINED);

    private final ChatMessageRepository chatMessageRepository;
    private final ChatMessageTransactionRepository chatMessageTransactionRepository;
    private final GroupRoomRepository groupRoomRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final MemberRepository memberRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionShareRepository transactionShareRepository;
    private final MonthlySummaryRepository monthlySummaryRepository;
    private final GroupMemberValidator groupMemberValidator;
    private final ChatMessageRecorder chatMessageRecorder;
    private final ChatMessageAssembler assembler;

    /** TEXT(content 만) / IMAGE(imageUrl 만) */
    public ChatMessageResponse send(Long groupId, Long memberId, ChatMessageSendRequest request) {
        GroupRoom group = groupMemberValidator.getMembership(groupId, memberId).getGroup();
        Member sender = memberRepository.getReferenceById(memberId);
        ChatMessage message;
        if (request.type() == ChatSendType.TEXT) {
            if (request.content() == null || request.content().isBlank() || request.imageUrl() != null) {
                throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "TEXT 는 내용만 보내 주세요.");
            }
            message = ChatMessage.text(group, sender, request.content());
        } else {
            if (request.imageUrl() == null || request.content() != null) {
                throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "IMAGE 는 사진 주소만 보내 주세요.");
            }
            message = ChatMessage.image(group, sender, request.imageUrl());
        }
        return toResponse(chatMessageRecorder.record(message), group, memberId);
    }

    /** 내 지출 내역들을 카드 1개로 보낸다. */
    public ChatMessageResponse shareTransactions(Long groupId, Long memberId, List<Long> transactionIds) {
        GroupRoom group = groupMemberValidator.getMembership(groupId, memberId).getGroup();
        List<Transaction> transactions = getShareableTransactions(memberId, new LinkedHashSet<>(transactionIds));
        return toResponse(sendTransactionCard(group, memberId, transactions), group, memberId);
    }

    /**
     * 내역마다 고른 그룹으로 보낸다. 그룹마다 그 그룹에 보낼 내역을 카드 1개로 묶는다.
     * 그룹은 모두 내 그룹이어야 하고(아니면 403), 내역은 모두 내 지출이어야 한다.
     */
    public List<TransactionShareResponse> shareTransactionsToGroups(Long memberId, TransactionShareRequest request) {
        Map<Long, Set<Long>> transactionIdsByGroup = new LinkedHashMap<>();
        Set<Long> allTransactionIds = new LinkedHashSet<>();
        for (TransactionShareRequest.Item item : request.items()) {
            allTransactionIds.add(item.transactionId());
            for (Long groupId : item.groupIds()) {
                transactionIdsByGroup.computeIfAbsent(groupId, id -> new LinkedHashSet<>()).add(item.transactionId());
            }
        }
        Set<Long> myGroupIds = new HashSet<>(
                groupMemberRepository.findGroupIdsOfMember(memberId, transactionIdsByGroup.keySet()));
        if (!myGroupIds.containsAll(transactionIdsByGroup.keySet())) {
            throw new BusinessException(GroupErrorCode.NOT_GROUP_MEMBER);
        }
        Map<Long, Transaction> transactions = getShareableTransactions(memberId, allTransactionIds).stream()
                .collect(Collectors.toMap(Transaction::getId, Function.identity()));
        Map<Long, GroupRoom> groups = groupRoomRepository.findAllById(transactionIdsByGroup.keySet()).stream()
                .collect(Collectors.toMap(GroupRoom::getId, Function.identity()));

        List<TransactionShareResponse> responses = new ArrayList<>();
        transactionIdsByGroup.forEach((groupId, ids) -> {
            GroupRoom group = groups.get(groupId);
            List<Transaction> cardTransactions = ids.stream().map(transactions::get).toList();
            ChatMessage card = sendTransactionCard(group, memberId, cardTransactions);
            responses.add(new TransactionShareResponse(groupId, toResponse(card, group, memberId)));
        });
        return responses;
    }

    /**
     * 내역 수정의 "그룹에 공유". groupIds 로 공유 그룹을 바꾼다 (빈 목록이면 전부 해제).
     * 새로 추가된 그룹에는 이 내역만 담은 소비 공유 카드를 보내고, 빠진 그룹은 공유 행을 지우고 그 그룹 카드에서 이 내역을 뺀다
     * (내역 삭제처럼 카드에서 빠지고, 남은 내역이 없으면 삭제된 카드로 보인다).
     * 그룹은 모두 지금 내 그룹이어야 하고(아니면 403), 공유하려면 지출이어야 한다(아니면 400).
     * 이미 나간 그룹의 공유는 응답에 보이지 않으므로 건드리지 않는다. 내역 소유자 확인은 호출하는 쪽에서 한다.
     */
    public void replaceTransactionShares(Long memberId, Transaction transaction, Collection<Long> groupIds) {
        Set<Long> requested = new LinkedHashSet<>(groupIds);
        Set<Long> myGroupIds = new HashSet<>(groupMemberRepository.findGroupIdsByMemberId(memberId));
        if (!myGroupIds.containsAll(requested)) {
            throw new BusinessException(GroupErrorCode.NOT_GROUP_MEMBER);
        }
        if (!requested.isEmpty() && !transaction.isExpense()) {
            throw new BusinessException(GroupErrorCode.ONLY_EXPENSE_SHAREABLE);
        }
        Set<Long> current = new HashSet<>(transactionShareRepository.findGroupIdsByTransactionId(transaction.getId()));
        current.retainAll(myGroupIds);

        List<Long> removed = current.stream().filter(groupId -> !requested.contains(groupId)).toList();
        if (!removed.isEmpty()) {
            transactionShareRepository.deleteByTransactionIdAndGroupIdIn(transaction.getId(), removed);
            chatMessageTransactionRepository.deleteByTransactionIdAndGroupIdIn(transaction.getId(), removed);
        }
        List<Long> added = requested.stream().filter(groupId -> !current.contains(groupId)).toList();
        if (added.isEmpty()) {
            return;
        }
        Map<Long, GroupRoom> groups = groupRoomRepository.findAllById(added).stream()
                .collect(Collectors.toMap(GroupRoom::getId, Function.identity()));
        for (Long groupId : added) {
            sendTransactionCard(groups.get(groupId), memberId, List.of(transaction));
        }
    }

    /** 월말결산 공유. 아낀 금액 = 그 달 목표 - 지출 (서버 계산, 음수 가능). 목표가 없으면 400. */
    public ChatMessageResponse shareMonthlyRecap(Long groupId, Long memberId, YearMonth yearMonth) {
        GroupRoom group = groupMemberValidator.getMembership(groupId, memberId).getGroup();
        MonthlySummary monthly = monthlySummaryRepository.findByMemberIdAndMonth(memberId, yearMonth.atDay(1))
                .filter(MonthlySummary::hasBudget)
                .orElseThrow(() -> new BusinessException(GroupErrorCode.BUDGET_NOT_SET));
        ChatMessage message = chatMessageRecorder.record(ChatMessage.shareMonthlyRecap(group,
                memberRepository.getReferenceById(memberId), yearMonth, monthly.getRemainingBudget()));
        return toResponse(message, group, memberId);
    }

    /**
     * 커서 조회. 결과는 항상 오래된 순이다.
     * beforeId: 그보다 오래된 size 개 / afterId: 그 이후 size 개 / 둘 다 없으면 최신 size 개. 둘 다 주면 400.
     */
    @Transactional(readOnly = true)
    public ChatMessageListResponse getMessages(Long groupId, Long memberId, Long beforeId, Long afterId, int size) {
        if (beforeId != null && afterId != null) {
            throw new BusinessException(GroupErrorCode.INVALID_CURSOR);
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(GroupErrorCode.INVALID_PAGE_SIZE);
        }
        GroupRoom group = groupMemberValidator.getMembership(groupId, memberId).getGroup();
        long fromId = joinBoundary(groupId, memberId);
        PageRequest page = PageRequest.of(0, size + 1);

        List<ChatMessage> messages;
        if (afterId != null) {
            messages = chatMessageRepository.findAfter(groupId, fromId, afterId, page);
        } else if (beforeId != null) {
            messages = chatMessageRepository.findBefore(groupId, fromId, beforeId, page);
        } else {
            messages = chatMessageRepository.findLatest(groupId, fromId, page);
        }
        boolean hasMore = messages.size() > size;
        List<ChatMessage> slice = new ArrayList<>(messages.subList(0, Math.min(size, messages.size())));
        if (afterId == null) {
            Collections.reverse(slice);
        }
        return new ChatMessageListResponse(assembler.toResponses(slice, group, memberId), hasMore);
    }

    /** 읽음 위치를 옮긴다 (앞으로만). 다른 방의 메시지(또는 없는 메시지)면 400. */
    public ReadResponse read(Long groupId, Long memberId, Long messageId) {
        GroupMember membership = groupMemberValidator.getMembership(groupId, memberId);
        boolean inGroup = chatMessageRepository.findById(messageId)
                .map(message -> message.getGroup().getId().equals(groupId))
                .orElse(false);
        if (!inGroup) {
            throw new BusinessException(GroupErrorCode.MESSAGE_NOT_IN_GROUP);
        }
        membership.read(messageId);
        long unread = chatMessageRepository.countUnreadInGroup(groupId, membership.getLastReadMessageId(), memberId);
        return new ReadResponse(membership.getLastReadMessageId(), unread);
    }

    private long joinBoundary(Long groupId, Long memberId) {
        Long joinMessageId = chatMessageRepository.findLastJoinMessageId(groupId, memberId, JOIN_TYPES);
        return joinMessageId == null ? 0L : joinMessageId;
    }

    /** 내 지출 내역만. 없거나 삭제된 내역 404(T001), 남의 내역 403(T002), 수입 400(G009). 요청 순서를 지킨다. */
    private List<Transaction> getShareableTransactions(Long memberId, Collection<Long> transactionIds) {
        Map<Long, Transaction> found = transactionRepository.findAllById(transactionIds).stream()
                .collect(Collectors.toMap(Transaction::getId, Function.identity()));
        if (found.size() != transactionIds.size()) {
            throw new BusinessException(TransactionErrorCode.TRANSACTION_NOT_FOUND);
        }
        List<Transaction> transactions = transactionIds.stream().map(found::get).toList();
        for (Transaction transaction : transactions) {
            if (!transaction.isOwner(memberId)) {
                throw new BusinessException(TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
            }
            if (!transaction.isExpense()) {
                throw new BusinessException(GroupErrorCode.ONLY_EXPENSE_SHAREABLE);
            }
        }
        return transactions;
    }

    private ChatMessage sendTransactionCard(GroupRoom group, Long memberId, List<Transaction> transactions) {
        ChatMessage card = chatMessageRecorder.record(
                ChatMessage.shareTransactions(group, memberRepository.getReferenceById(memberId), transactions));
        for (Transaction transaction : transactions) {
            chatMessageTransactionRepository.save(ChatMessageTransaction.create(card, transaction));
        }
        saveShares(group, transactions);
        return card;
    }

    /** 카드를 보낸 그룹을 내역의 공유 그룹(TransactionShare)으로 남긴다. 이미 공유된 내역은 건너뛴다. */
    private void saveShares(GroupRoom group, List<Transaction> transactions) {
        Set<Long> alreadyShared = new HashSet<>(transactionShareRepository.findSharedTransactionIds(group.getId(),
                transactions.stream().map(Transaction::getId).toList()));
        for (Transaction transaction : transactions) {
            if (alreadyShared.add(transaction.getId())) {
                transactionShareRepository.save(TransactionShare.create(transaction, group));
            }
        }
    }

    private ChatMessageResponse toResponse(ChatMessage message, GroupRoom group, Long memberId) {
        return assembler.toResponses(List.of(message), group, memberId).get(0);
    }
}
