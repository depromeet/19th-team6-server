package com.example.demo.service.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.group.ChatMessageListResponse;
import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatSendType;
import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupSummaryResponse;
import com.example.demo.dto.group.ReadResponse;
import com.example.demo.dto.group.SharedTransactionResponse;
import com.example.demo.dto.group.ShouldIBuyCardProductResponse;
import com.example.demo.dto.group.ShouldIBuyCardResponse;
import com.example.demo.dto.group.TransactionShareRequest;
import com.example.demo.dto.group.TransactionShareResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.group.MessageType;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.event.ChatEventPublisher;
import com.example.demo.service.group.event.ChatEvent;
import com.example.demo.service.group.event.ChatEventType;
import com.example.demo.service.group.event.ChatMessageEventRelay;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 그룹 채팅 전송 · 커서 조회 · 읽음 · 소비 공유 · 카드 상태를 검증한다.
 * 커밋 후 이벤트(ChatEventPublisher) 확인을 위해 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ChatMessageService.class, ChatMessageAssembler.class, ChatMessageRecorder.class, GroupService.class,
        GroupMemberValidator.class, InviteCodeGenerator.class, ChatMessageEventRelay.class, JpaAuditingConfig.class,
        ChatMessageServiceJpaTest.TestConfig.class})
class ChatMessageServiceJpaTest {

    private static final Instant NOW = Instant.parse("2026-12-18T03:00:00Z");

    /** 커밋 후 호출된 이벤트를 모은다 */
    static class RecordingChatEventPublisher implements ChatEventPublisher {
        final List<ChatEvent> events = new CopyOnWriteArrayList<>();
        volatile boolean failing;

        @Override
        public void publish(ChatEvent event) {
            if (failing) {
                throw new IllegalStateException("발행 장애");
            }
            events.add(event);
        }
    }

    @TestConfiguration
    static class TestConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));
        }

        @Bean
        RecordingChatEventPublisher chatEventPublisher() {
            return new RecordingChatEventPublisher();
        }
    }

    @Autowired
    private ChatMessageService chatService;
    @Autowired
    private GroupService groupService;
    @Autowired
    private ChatMessageRecorder chatMessageRecorder;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private RecordingChatEventPublisher eventPublisher;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private Long ownerId;
    private Long friendId;
    private Long strangerId;
    private Long groupId;
    private String inviteCode;
    private Long foodId;
    private Long salaryId;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        ownerId = newMember("owner");
        friendId = newMember("friend");
        strangerId = newMember("stranger");
        var group = groupService.create(ownerId, new GroupCreateRequest("절약방", null));
        groupId = group.id();
        inviteCode = group.inviteCode();
        groupService.join(friendId, inviteCode);
        foodId = tx.execute(status -> {
            TransactionCategory food = TransactionCategory.createDefault("식비", "food", TransactionType.EXPENSE, 1);
            TransactionCategory salary = TransactionCategory.createDefault("월급", "salary", TransactionType.INCOME, 1);
            em.persist(food);
            em.persist(salary);
            salaryId = salary.getId();
            return food.getId();
        });
        eventPublisher.events.clear();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("update should_i_buy_post set purchased_product_id = null");
        for (String table : List.of("transaction_share", "chat_message_transaction", "should_i_buy_share", "chat_message",
                "should_i_buy_product_image", "should_i_buy_product", "should_i_buy_post", "transactions",
                "monthly_summary", "transaction_category", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- 전송 / 이벤트 ----

    @Test
    void 텍스트와_사진을_보내고_커밋_후_이벤트가_한_번씩_호출된다() {
        ChatMessageResponse text = chatService.send(groupId, ownerId, text("안녕"));
        ChatMessageResponse image = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.IMAGE, null, "https://img/1.png"));

        assertThat(text.content()).isEqualTo("안녕");
        assertThat(text.isMine()).isTrue();
        assertThat(text.sender().memberId()).isEqualTo(ownerId);
        assertThat(image.imageUrl()).isEqualTo("https://img/1.png");
        assertThat(image.content()).isNull();
        assertThat(eventPublisher.events).containsExactly(ChatEvent.message(groupId, text.id()),
                ChatEvent.message(groupId, image.id()));
    }

    @Test
    void 커밋_후_발행이_실패해도_전송은_성공한다() {
        eventPublisher.failing = true;
        try {
            ChatMessageResponse sent = chatService.send(groupId, ownerId, text("장애 중에도"));

            assertThat(sent.content()).isEqualTo("장애 중에도");
            assertThat(count("select count(*) from chat_message where content = '장애 중에도'")).isEqualTo(1);
        } finally {
            eventPublisher.failing = false;
        }
    }

    @Test
    void 롤백되면_이벤트를_호출하지_않는다() {
        Long othersTransaction = expense(strangerId, "남의 학식", 5000);

        assertError(() -> chatService.shareTransactions(groupId, ownerId, List.of(othersTransaction)),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        tx.executeWithoutResult(status -> {
            ChatMessage message = ChatMessage.text(em.find(GroupRoom.class, groupId), em.find(Member.class, ownerId),
                    "롤백될 메시지");
            chatMessageRecorder.record(message);
            status.setRollbackOnly();
        });

        assertThat(eventPublisher.events).isEmpty();
        assertThat(count("select count(*) from chat_message where content = '롤백될 메시지'")).isZero();
    }

    @Test
    void 텍스트와_사진_형식이_맞지_않으면_400() {
        assertError(() -> chatService.send(groupId, ownerId, new ChatMessageSendRequest(ChatSendType.TEXT, " ", null)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.IMAGE, "글", "https://img")),
                CommonErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 멤버가_아니면_모든_기능이_403() {
        assertError(() -> chatService.send(groupId, strangerId, text("x")), GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> chatService.getMessages(groupId, strangerId, null, null, 50), GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> chatService.read(groupId, strangerId, 1L), GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> chatService.shareMonthlyRecap(groupId, strangerId, YearMonth.of(2026, 12)),
                GroupErrorCode.NOT_GROUP_MEMBER);
        Long mine = expense(strangerId, "학식", 5000);
        assertError(() -> chatService.shareTransactions(groupId, strangerId, List.of(mine)),
                GroupErrorCode.NOT_GROUP_MEMBER);
    }

    // ---- 커서 조회 ----

    @Test
    void 커서로_앞뒤로_넘겨도_누락이나_중복이_없다() {
        for (int i = 0; i < 23; i++) {
            chatService.send(groupId, i % 2 == 0 ? ownerId : friendId, text("메시지 " + i));
        }
        List<Long> expected = jdbcTemplate.queryForList(
                "select id from chat_message where group_id = ? order by id", Long.class, groupId);
        assertThat(expected).hasSize(25);   // GROUP_CREATED + MEMBER_JOINED + 23

        // 최신에서 과거로
        List<Long> backward = new ArrayList<>();
        ChatMessageListResponse page = chatService.getMessages(groupId, ownerId, null, null, 10);
        int pages = 1;
        backward.addAll(0, ids(page));
        while (page.hasMore()) {
            page = chatService.getMessages(groupId, ownerId, ids(page).get(0), null, 10);
            backward.addAll(0, ids(page));
            pages++;
        }
        assertThat(backward).containsExactlyElementsOf(expected);
        assertThat(pages).isEqualTo(3);

        // 과거에서 최신으로
        List<Long> forward = new ArrayList<>();
        Long cursor = 0L;
        do {
            page = chatService.getMessages(groupId, ownerId, null, cursor, 7);
            forward.addAll(ids(page));
            cursor = forward.get(forward.size() - 1);
        } while (page.hasMore());
        assertThat(forward).containsExactlyElementsOf(expected);
        assertThat(new HashSet<>(forward)).hasSize(forward.size());
    }

    @Test
    void 커서와_size_검증() {
        assertError(() -> chatService.getMessages(groupId, ownerId, 10L, 5L, 50), GroupErrorCode.INVALID_CURSOR);
        assertError(() -> chatService.getMessages(groupId, ownerId, null, null, 0), GroupErrorCode.INVALID_PAGE_SIZE);
        assertError(() -> chatService.getMessages(groupId, ownerId, null, null, 101), GroupErrorCode.INVALID_PAGE_SIZE);
        assertThat(chatService.getMessages(groupId, ownerId, null, null, 100).messages()).hasSize(2);
    }

    @Test
    void 가입_전_메시지는_보이지_않고_재가입하면_다시_가입한_뒤부터_보인다() {
        Long newbie = newMember("newbie");
        chatService.send(groupId, ownerId, text("들어오기 전"));
        groupService.join(newbie, inviteCode);
        chatService.send(groupId, ownerId, text("들어온 뒤"));

        ChatMessageListResponse first = chatService.getMessages(groupId, newbie, null, null, 50);
        assertThat(first.messages()).extracting(ChatMessageResponse::type)
                .containsExactly(MessageType.MEMBER_JOINED, MessageType.TEXT);
        assertThat(first.messages().get(1).content()).isEqualTo("들어온 뒤");
        assertThat(first.hasMore()).isFalse();
        Long joinId = first.messages().get(0).id();
        assertThat(chatService.getMessages(groupId, newbie, joinId, null, 50).messages()).isEmpty();
        assertThat(chatService.getMessages(groupId, newbie, null, 0L, 50).messages()).hasSize(2);

        groupService.leave(groupId, newbie);
        chatService.send(groupId, ownerId, text("나간 사이"));
        groupService.join(newbie, inviteCode);

        ChatMessageListResponse rejoined = chatService.getMessages(groupId, newbie, null, null, 50);
        assertThat(rejoined.messages()).extracting(ChatMessageResponse::type).containsExactly(MessageType.MEMBER_JOINED);
        assertThat(rejoined.messages().get(0).id()).isGreaterThan(joinId);
    }

    @Test
    void 시스템_메시지는_type_닉네임_그룹_이름만() {
        ChatMessageResponse joined = chatService.getMessages(groupId, ownerId, null, null, 50).messages().get(1);

        assertThat(joined.type()).isEqualTo(MessageType.MEMBER_JOINED);
        assertThat(joined.system().nickname()).isEqualTo("friend");
        assertThat(joined.system().groupName()).isEqualTo("절약방");
        assertThat(joined.sender()).isNull();
        assertThat(joined.isMine()).isFalse();
        assertThat(joined.content()).isNull();
    }

    // ---- 읽음 ----

    @Test
    void 읽음_위치는_앞으로만_이동하고_다른_방_메시지는_400() {
        Long m1 = chatService.send(groupId, friendId, text("1")).id();
        Long m2 = chatService.send(groupId, friendId, text("2")).id();
        chatService.send(groupId, friendId, text("3"));

        ReadResponse read = chatService.read(groupId, ownerId, m2);
        assertThat(read.lastReadMessageId()).isEqualTo(m2);
        assertThat(read.unreadCount()).isEqualTo(1);
        assertThat(chatService.read(groupId, ownerId, m1).lastReadMessageId()).isEqualTo(m2);

        Long otherGroup = groupService.create(ownerId, new GroupCreateRequest("다른 방", null)).id();
        Long otherMessage = chatService.send(otherGroup, ownerId, text("다른 방")).id();
        assertError(() -> chatService.read(groupId, ownerId, otherMessage), GroupErrorCode.MESSAGE_NOT_IN_GROUP);
        assertError(() -> chatService.read(groupId, ownerId, 999_999L), GroupErrorCode.MESSAGE_NOT_IN_GROUP);
    }

    // ---- 소비 공유 ----

    @Test
    void 내_지출만_카드_1개로_보내고_남의_내역_수입_없는_내역은_막는다() {
        Long lunch = expense(ownerId, "학식", 5500);
        Long coffee = expense(ownerId, "커피", 4500);

        ChatMessageResponse card = chatService.shareTransactions(groupId, ownerId, List.of(lunch, coffee, lunch));
        assertThat(card.type()).isEqualTo(MessageType.TRANSACTION);
        assertThat(card.transactionCard().deleted()).isFalse();
        assertThat(card.transactionCard().items()).extracting(SharedTransactionResponse::transactionId)
                .containsExactlyInAnyOrder(lunch, coffee);

        Long others = expense(friendId, "친구 학식", 5000);
        Long income = tx.execute(status -> persistTransaction(ownerId, salaryId, "월급", 1_000_000));
        long before = count("select count(*) from chat_message where type = 'TRANSACTION'");
        assertError(() -> chatService.shareTransactions(groupId, ownerId, List.of(lunch, others)),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        assertError(() -> chatService.shareTransactions(groupId, ownerId, List.of(income)),
                GroupErrorCode.ONLY_EXPENSE_SHAREABLE);
        assertError(() -> chatService.shareTransactions(groupId, ownerId, List.of(999_999L)),
                TransactionErrorCode.TRANSACTION_NOT_FOUND);
        assertThat(count("select count(*) from chat_message where type = 'TRANSACTION'")).isEqualTo(before);
    }

    @Test
    void 여러_그룹에_공유하면_그룹마다_카드_1개로_묶는다() {
        Long group2 = groupService.create(ownerId, new GroupCreateRequest("두번째 방", null)).id();
        Long t1 = expense(ownerId, "학식", 5500);
        Long t2 = expense(ownerId, "커피", 4500);
        Long t3 = expense(ownerId, "택시", 12000);

        List<TransactionShareResponse> responses = chatService.shareTransactionsToGroups(ownerId,
                new TransactionShareRequest(List.of(
                        new TransactionShareRequest.Item(t1, List.of(groupId, group2)),
                        new TransactionShareRequest.Item(t2, List.of(groupId)),
                        new TransactionShareRequest.Item(t3, List.of(group2, group2)))));

        assertThat(responses).extracting(TransactionShareResponse::groupId).containsExactly(groupId, group2);
        assertThat(itemIds(responses.get(0).message())).containsExactlyInAnyOrder(t1, t2);
        assertThat(itemIds(responses.get(1).message())).containsExactlyInAnyOrder(t1, t3);
        assertThat(count("select count(*) from chat_message where type = 'TRANSACTION'")).isEqualTo(2);
        assertThat(count("select count(*) from chat_message_transaction")).isEqualTo(4);
        assertThat(count("select count(*) from transaction_share")).isEqualTo(4);
        List<Long> cardIds = responses.stream().map(response -> response.message().id()).toList();
        assertThat(eventPublisher.events).filteredOn(event -> cardIds.contains(event.id()))
                .allSatisfy(event -> assertThat(event.type()).isEqualTo(ChatEventType.MESSAGE))
                .extracting(ChatEvent::groupId).containsExactly(groupId, group2);
    }

    @Test
    void 내_그룹이_아니거나_남의_내역이면_여러_그룹_공유는_전부_막힌다() {
        Long strangerGroup = groupService.create(strangerId, new GroupCreateRequest("남의 방", null)).id();
        Long mine = expense(ownerId, "학식", 5500);
        Long others = expense(friendId, "친구 커피", 4500);

        assertError(() -> chatService.shareTransactionsToGroups(ownerId, new TransactionShareRequest(List.of(
                new TransactionShareRequest.Item(mine, List.of(groupId, strangerGroup))))),
                GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> chatService.shareTransactionsToGroups(ownerId, new TransactionShareRequest(List.of(
                new TransactionShareRequest.Item(mine, List.of(groupId)),
                new TransactionShareRequest.Item(others, List.of(groupId))))),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        assertThat(count("select count(*) from chat_message where type = 'TRANSACTION'")).isZero();
    }

    @Test
    void 소비_카드는_조회_시점_값이고_삭제된_내역은_빠지며_전부_삭제되면_deleted() {
        Long lunch = expense(ownerId, "학식", 5500);
        Long coffee = expense(ownerId, "커피", 4500);
        chatService.shareTransactions(groupId, ownerId, List.of(lunch, coffee));
        assertThat(preview(ownerId)).isEqualTo("학식 외 1건");

        jdbcTemplate.update("update transactions set amount = 9900, content = '라떼' where id = ?", coffee);
        jdbcTemplate.update("update transactions set deleted_at = ? where id = ?", LocalDateTime.now(), lunch);
        ChatMessageResponse card = lastMessage(ownerId);
        assertThat(card.transactionCard().deleted()).isFalse();
        assertThat(card.transactionCard().items()).singleElement().satisfies(item -> {
            assertThat(item.content()).isEqualTo("라떼");
            assertThat(item.amount()).isEqualTo(9900);
        });
        assertThat(preview(ownerId)).isEqualTo("라떼");

        jdbcTemplate.update("update transactions set deleted_at = ? where id = ?", LocalDateTime.now(), coffee);
        ChatMessageResponse allDeleted = lastMessage(ownerId);
        assertThat(allDeleted.transactionCard().deleted()).isTrue();
        assertThat(allDeleted.transactionCard().items()).isEmpty();
        assertThat(preview(ownerId)).isNull();
    }

    // ---- 살까말까 카드 / 월말결산 ----

    @Test
    void 살까말까_카드는_조회_시점_상태이고_삭제되면_deleted로_내용을_비운다() {
        Long postId = shareShouldIBuy("에어팟 살까", "https://img/airpods.png");
        jdbcTemplate.update("update should_i_buy_post set vote_count = 3 where id = ?", postId);

        ChatMessageResponse card = lastMessage(friendId);
        assertThat(card.shouldIBuy().deleted()).isFalse();
        assertThat(card.shouldIBuy().title()).isEqualTo("에어팟 살까");
        assertThat(card.shouldIBuy().voteCount()).isEqualTo(3);
        assertThat(card.shouldIBuy().status()).isEqualTo(ShouldIBuyState.OPEN);
        assertThat(card.shouldIBuy().purchasedProductId()).isNull();
        assertThat(card.shouldIBuy().closedAt()).isNull();
        assertThat(card.shouldIBuy().products()).singleElement().satisfies(product -> {
            assertThat(product.name()).isNull();
            assertThat(product.price()).isEqualTo(1000);
            assertThat(product.thumbnailUrl()).isEqualTo("https://img/airpods.png");
        });
        assertThat(preview(friendId)).isEqualTo("에어팟 살까");

        jdbcTemplate.update("update should_i_buy_post set deleted_at = ? where id = ?", LocalDateTime.now(), postId);
        ChatMessageResponse deleted = lastMessage(friendId);
        assertThat(deleted.shouldIBuy().deleted()).isTrue();
        assertThat(deleted.shouldIBuy().id()).isEqualTo(postId);
        assertThat(deleted.shouldIBuy().title()).isNull();
        assertThat(deleted.shouldIBuy().products()).isEmpty();
        assertThat(preview(friendId)).isNull();
    }

    @Test
    void 뭐살까_카드는_상품_2개를_순서대로_주고_결정하면_산_상품과_결정_시각이_채워진다() {
        LocalDateTime closedAt = LocalDateTime.of(2026, 12, 18, 13, 0);
        Long productB = tx.execute(status -> {
            Member author = em.find(Member.class, ownerId);
            GroupRoom group = em.find(GroupRoom.class, groupId);
            ShouldIBuyPost post = ShouldIBuyPost.builder().author(author).type(ShouldIBuyType.CHOICE)
                    .title("뭐 살까").closesAt(LocalDateTime.of(2026, 12, 19, 12, 0)).build();
            em.persist(post);
            em.persist(ShouldIBuyProduct.create(post, "A 화이트", 1000, null, List.of("https://img/a1", "https://img/a2"), 0));
            ShouldIBuyProduct b = ShouldIBuyProduct.create(post, "B 블랙", 2000, null, List.of(), 1);
            em.persist(b);
            em.persist(ShouldIBuyShare.create(post, group));
            em.persist(ChatMessage.shareShouldIBuyPost(group, author, post));
            em.flush();
            post.close(ShouldIBuyDecision.BUY, b, null, closedAt);
            return b.getId();
        });

        ShouldIBuyCardResponse card = lastMessage(friendId).shouldIBuy();

        assertThat(card.products()).extracting(ShouldIBuyCardProductResponse::name).containsExactly("A 화이트", "B 블랙");
        assertThat(card.products()).extracting(ShouldIBuyCardProductResponse::price).containsExactly(1000, 2000);
        assertThat(card.products()).extracting(ShouldIBuyCardProductResponse::thumbnailUrl)
                .containsExactly("https://img/a1", null);
        assertThat(card.status()).isEqualTo(ShouldIBuyState.DECIDED);
        assertThat(card.purchasedProductId()).isEqualTo(productB);
        assertThat(card.closedAt()).isEqualTo(closedAt);
    }

    @Test
    void 월말결산은_목표에서_지출을_뺀_금액을_저장하고_목표가_없으면_400() {
        assertError(() -> chatService.shareMonthlyRecap(groupId, ownerId, YearMonth.of(2026, 12)),
                GroupErrorCode.BUDGET_NOT_SET);
        Long summaryId = tx.execute(status -> {
            MonthlySummary summary = MonthlySummary.create(em.find(Member.class, ownerId), YearMonth.of(2026, 12));
            em.persist(summary);
            return summary.getId();
        });
        assertError(() -> chatService.shareMonthlyRecap(groupId, ownerId, YearMonth.of(2026, 12)),
                GroupErrorCode.BUDGET_NOT_SET);

        jdbcTemplate.update("update monthly_summary set budget_amount = 100000, total_expense = 130000 where id = ?",
                summaryId);
        ChatMessageResponse recap = chatService.shareMonthlyRecap(groupId, ownerId, YearMonth.of(2026, 12));

        assertThat(recap.monthlyRecap().yearMonth()).isEqualTo(YearMonth.of(2026, 12));
        assertThat(recap.monthlyRecap().savedAmount()).isEqualTo(-30000);
        assertThat(lastMessage(friendId).monthlyRecap().savedAmount()).isEqualTo(-30000);
    }

    // ---- N+1 ----

    @Test
    void 메시지_조회_쿼리_수는_메시지_수와_카드_수와_상관없다() {
        sendOneOfEach(0);
        long few = countQueries(() -> chatService.getMessages(groupId, friendId, null, null, 100));

        for (int i = 1; i <= 5; i++) {
            sendOneOfEach(i);
        }
        long many = countQueries(() -> chatService.getMessages(groupId, friendId, null, null, 100));

        // friend 는 자기 입장 메시지부터 보인다 (GROUP_CREATED 는 가입 전)
        assertThat(chatService.getMessages(groupId, friendId, null, null, 100).messages()).hasSize(1 + 6 * 4);
        assertThat(many).isEqualTo(few);
    }

    /** 텍스트 · 사진 · 소비 공유 카드 · 살까말까 카드를 하나씩 */
    private void sendOneOfEach(int i) {
        chatService.send(groupId, friendId, text("메시지 " + i));
        chatService.send(groupId, friendId, new ChatMessageSendRequest(ChatSendType.IMAGE, null, "https://p/" + i));
        chatService.shareTransactions(groupId, ownerId, List.of(expense(ownerId, "학식" + i, 1000 + i)));
        shareShouldIBuy("살까 " + i, "https://img/" + i);
    }

    // ---- helpers ----

    private static ChatMessageSendRequest text(String content) {
        return new ChatMessageSendRequest(ChatSendType.TEXT, content, null);
    }

    private Long newMember(String name) {
        return memberRepository.save(Member.create(Provider.KAKAO, name, name, null)).getId();
    }

    private Long expense(Long memberId, String content, int amount) {
        return tx.execute(status -> persistTransaction(memberId, foodId, content, amount));
    }

    private Long persistTransaction(Long memberId, Long categoryId, String content, int amount) {
        Transaction transaction = Transaction.create(em.find(Member.class, memberId),
                em.find(TransactionCategory.class, categoryId), content, amount, LocalDate.of(2026, 12, 18));
        em.persist(transaction);
        return transaction.getId();
    }

    private Long shareShouldIBuy(String title, String imageUrl) {
        return tx.execute(status -> {
            Member author = em.find(Member.class, ownerId);
            GroupRoom group = em.find(GroupRoom.class, groupId);
            ShouldIBuyPost post = ShouldIBuyPost.builder().author(author).type(ShouldIBuyType.BUY_OR_NOT)
                    .title(title).closesAt(LocalDateTime.of(2026, 12, 19, 12, 0)).build();
            em.persist(post);
            em.persist(ShouldIBuyProduct.create(post, null, 1000, null, List.of(imageUrl), 0));
            em.persist(ShouldIBuyShare.create(post, group));
            em.persist(ChatMessage.shareShouldIBuyPost(group, author, post));
            return post.getId();
        });
    }

    private ChatMessageResponse lastMessage(Long viewerId) {
        List<ChatMessageResponse> messages = chatService.getMessages(groupId, viewerId, null, null, 1).messages();
        return messages.get(messages.size() - 1);
    }

    private String preview(Long viewerId) {
        return groupService.getGroups(viewerId, GroupFilter.ALL).stream()
                .filter(group -> group.id().equals(groupId))
                .map(GroupSummaryResponse::lastMessage)
                .findFirst()
                .orElseThrow()
                .content();
    }

    private static List<Long> ids(ChatMessageListResponse page) {
        return page.messages().stream().map(ChatMessageResponse::id).toList();
    }

    private static List<Long> itemIds(ChatMessageResponse card) {
        return card.transactionCard().items().stream().map(SharedTransactionResponse::transactionId).toList();
    }

    private long count(String sql) {
        return jdbcTemplate.queryForObject(sql, Long.class);
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
        });
    }
}
