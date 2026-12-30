package com.example.demo.service.group;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatSenderResponse;
import com.example.demo.dto.group.MonthlyRecapCardResponse;
import com.example.demo.dto.group.SharedTransactionResponse;
import com.example.demo.dto.group.ShouldIBuyCardProductResponse;
import com.example.demo.dto.group.ShouldIBuyCardResponse;
import com.example.demo.dto.group.SystemMessageResponse;
import com.example.demo.dto.group.TransactionCardResponse;
import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.ChatMessageTransaction;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.group.MessageType;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.repository.group.ChatMessageTransactionRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyProductRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 채팅 메시지 응답 · 미리보기 조립. 카드는 저장 당시가 아니라 조회 시점 상태로 만든다.
 * <ul>
 *     <li>소비 공유: 남은 내역만 (수정된 값 그대로), 전부 삭제됐으면 deleted=true</li>
 *     <li>살까말까: 지금 상태와 상품(순서대로, 상품별 첫 사진), 삭제된 글은 deleted=true 로 내용을 비움</li>
 *     <li>보낸 사람이 탈퇴한 TEXT · IMAGE · MONTHLY_RECAP: 메시지 자체를 deleted=true 로 (탈퇴할 때 내용도 비운다)</li>
 * </ul>
 * 메시지 수와 상관없이 쿼리는 카드 종류별로 한 번씩 (소비 내역 / 살까말까 / 상품+사진).
 * 넘기는 메시지는 보낸 사람을 fetch join 해서 가져와야 한다.
 */
@Component
@RequiredArgsConstructor
public class ChatMessageAssembler {

    private final ChatMessageTransactionRepository chatMessageTransactionRepository;
    private final ShouldIBuyPostRepository shouldIBuyPostRepository;
    private final ShouldIBuyProductRepository shouldIBuyProductRepository;
    private final Clock clock;

    /** 한 방의 메시지 응답 (순서 유지) */
    public List<ChatMessageResponse> toResponses(List<ChatMessage> messages, GroupRoom group, Long viewerId) {
        if (messages.isEmpty()) {
            return List.of();
        }
        Cards cards = loadCards(messages, true);
        LocalDateTime now = LocalDateTime.now(clock);
        return messages.stream().map(message -> toResponse(message, group, viewerId, cards, now)).toList();
    }

    /**
     * 채팅 목록의 마지막 메시지 미리보기 (메시지 id → 문구). 삭제된 내역 · 살까말까 이름이 남지 않게 조회 시점에 다시 만든다.
     * TEXT 는 내용, TRANSACTION 은 "남은 첫 내역 외 N건"(전부 삭제면 null), SHOULD_I_BUY 는 지금 제목(삭제면 null), 그 외 null.
     */
    public Map<Long, String> previews(List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            return Map.of();
        }
        Cards cards = loadCards(messages, false);
        Map<Long, String> previews = new HashMap<>();
        for (ChatMessage message : messages) {
            String preview = switch (message.getType()) {
                case TEXT -> isDeletedByWithdrawal(message) ? null : message.getContent();
                case TRANSACTION -> transactionPreview(cards.transactions(message.getId()));
                case SHOULD_I_BUY -> {
                    Long postId = postIdOf(message);
                    ShouldIBuyPost post = postId == null ? null : cards.posts().get(postId);
                    yield post == null ? null : post.getTitle();
                }
                default -> null;
            };
            if (preview != null) {
                previews.put(message.getId(), preview);
            }
        }
        return previews;
    }

    private ChatMessageResponse toResponse(ChatMessage message, GroupRoom group, Long viewerId, Cards cards,
                                           LocalDateTime now) {
        MessageType type = message.getType();
        if (type.isSystem()) {
            return new ChatMessageResponse(message.getId(), type, null, false, false, null, null, null, null, null,
                    new SystemMessageResponse(message.getSender().displayNickname(), group.getName()),
                    message.getCreatedAt());
        }
        if (isDeletedByWithdrawal(message)) {
            return new ChatMessageResponse(message.getId(), type, ChatSenderResponse.from(message.getSender()),
                    message.getSender().getId().equals(viewerId), true, null, null, null, null, null, null,
                    message.getCreatedAt());
        }
        TransactionCardResponse transactionCard = null;
        ShouldIBuyCardResponse shouldIBuy = null;
        MonthlyRecapCardResponse monthlyRecap = null;
        switch (type) {
            case TRANSACTION -> {
                List<SharedTransactionResponse> items = cards.transactions(message.getId()).stream()
                        .map(SharedTransactionResponse::from)
                        .toList();
                transactionCard = new TransactionCardResponse(items.isEmpty(), items);
            }
            case SHOULD_I_BUY -> shouldIBuy = shouldIBuyCard(postIdOf(message), cards, now);
            case MONTHLY_RECAP -> monthlyRecap = new MonthlyRecapCardResponse(
                    YearMonth.from(message.getRecapMonth()), message.getRecapSavedAmount());
            default -> {
            }
        }
        return new ChatMessageResponse(message.getId(), type, ChatSenderResponse.from(message.getSender()),
                message.getSender().getId().equals(viewerId), false,
                type == MessageType.TEXT ? message.getContent() : null,
                message.getImageUrl(), transactionCard, shouldIBuy, monthlyRecap, null, message.getCreatedAt());
    }

    /** 탈퇴한 회원이 보낸 글 · 사진 · 월말결산 (소비 공유 · 살까말까 카드는 원본이 지워져 카드가 deleted 로 보인다) */
    private static boolean isDeletedByWithdrawal(ChatMessage message) {
        MessageType type = message.getType();
        return (type == MessageType.TEXT || type == MessageType.IMAGE || type == MessageType.MONTHLY_RECAP)
                && message.getSender().isWithdrawn();
    }

    private static ShouldIBuyCardResponse shouldIBuyCard(Long postId, Cards cards, LocalDateTime now) {
        ShouldIBuyPost post = postId == null ? null : cards.posts().get(postId);
        if (post == null) {
            return ShouldIBuyCardResponse.deleted(postId);
        }
        return new ShouldIBuyCardResponse(post.getId(), false, post.getType(), post.getTitle(),
                ShouldIBuyState.of(post, now), post.getVoteCount(), post.getClosesAt(),
                DecisionOutcome.from(post.getDecision()),
                post.getPurchasedProduct() == null ? null : post.getPurchasedProduct().getId(),
                post.getClosedAt(),
                cards.products().getOrDefault(post.getId(), List.of()));
    }

    private static String transactionPreview(List<Transaction> transactions) {
        if (transactions.isEmpty()) {
            return null;
        }
        String preview = transactions.get(0).getContent();
        return transactions.size() > 1 ? preview + " 외 " + (transactions.size() - 1) + "건" : preview;
    }

    /**
     * 살까말까 id (지연 로딩 프록시라 삭제된 글이어도 조회 없이 FK 만 읽는다).
     * 작성자가 탈퇴해서 글이 지워졌으면 FK 가 비어 있어 null.
     */
    private static Long postIdOf(ChatMessage message) {
        return message.getShouldIBuyPost() == null ? null : message.getShouldIBuyPost().getId();
    }

    private Cards loadCards(List<ChatMessage> messages, boolean withProducts) {
        List<Long> transactionMessageIds = messages.stream()
                .filter(message -> message.getType() == MessageType.TRANSACTION)
                .map(ChatMessage::getId)
                .toList();
        List<Long> postIds = messages.stream()
                .filter(message -> message.getType() == MessageType.SHOULD_I_BUY && message.getShouldIBuyPost() != null)
                .map(ChatMessageAssembler::postIdOf)
                .distinct()
                .toList();

        Map<Long, List<Transaction>> transactions = transactionMessageIds.isEmpty() ? Map.of()
                : chatMessageTransactionRepository.findAllWithTransactionByMessageIdIn(transactionMessageIds).stream()
                        .collect(Collectors.groupingBy(link -> link.getMessage().getId(), LinkedHashMap::new,
                                Collectors.mapping(ChatMessageTransaction::getTransaction, Collectors.toList())));
        // 삭제된 글은 @SQLRestriction 으로 빠진다
        Map<Long, ShouldIBuyPost> posts = postIds.isEmpty() ? Map.of()
                : shouldIBuyPostRepository.findAllById(postIds).stream()
                        .collect(Collectors.toMap(ShouldIBuyPost::getId, Function.identity()));
        Map<Long, List<ShouldIBuyCardProductResponse>> products = !withProducts || posts.isEmpty() ? Map.of()
                : shouldIBuyProductRepository.findAllWithImagesByPostIdIn(posts.keySet()).stream()
                        .sorted(Comparator.comparingInt(ShouldIBuyProduct::getSortOrder))
                        .collect(Collectors.groupingBy(product -> product.getShouldIBuyPost().getId(),
                                Collectors.mapping(ChatMessageAssembler::toCardProduct, Collectors.toList())));
        return new Cards(transactions, posts, products);
    }

    private static ShouldIBuyCardProductResponse toCardProduct(ShouldIBuyProduct product) {
        List<String> images = ShouldIBuyProductResponse.imageUrlsOf(product);
        return new ShouldIBuyCardProductResponse(product.getId(), product.getName(), product.getPrice(),
                images.isEmpty() ? null : images.get(0));
    }

    private record Cards(
            Map<Long, List<Transaction>> transactionsByMessage,
            Map<Long, ShouldIBuyPost> posts,
            Map<Long, List<ShouldIBuyCardProductResponse>> products
    ) {
        List<Transaction> transactions(Long messageId) {
            return transactionsByMessage.getOrDefault(messageId, List.of());
        }
    }
}
