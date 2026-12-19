package com.example.demo.service.group.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatSendType;
import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.ChatMessageAssembler;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.ChatMessageService;
import com.example.demo.service.group.GroupMemberValidator;
import com.example.demo.service.group.GroupService;
import com.example.demo.service.group.InviteCodeGenerator;
import com.example.demo.service.group.event.ChatEvent;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 DB(H2)로 실시간 전송 대상과 내용을 검증한다. 웹소켓 세션은 보낸 메시지를 모으는 mock 이다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ChatRealtimeDispatcher.class, ChatSessionRegistry.class, ChatMessageService.class,
        ChatMessageAssembler.class, ChatMessageRecorder.class, GroupService.class, GroupMemberValidator.class,
        InviteCodeGenerator.class, JpaAuditingConfig.class, ChatRealtimeDispatcherJpaTest.TestConfig.class})
class ChatRealtimeDispatcherJpaTest {

    private static final AtomicInteger SESSION_SEQ = new AtomicInteger();

    @TestConfiguration
    static class TestConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        }

        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @Autowired
    private ChatRealtimeDispatcher dispatcher;
    @Autowired
    private ChatSessionRegistry registry;
    @Autowired
    private ChatMessageService chatService;
    @Autowired
    private GroupService groupService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Long ownerId;
    private Long friendId;
    private Long strangerId;
    private Long leaverId;
    private Long groupId;
    private String inviteCode;

    @BeforeEach
    void setUp() {
        ownerId = newMember("owner");
        friendId = newMember("friend");
        strangerId = newMember("stranger");
        leaverId = newMember("leaver");
        var group = groupService.create(ownerId, new GroupCreateRequest("절약방", null));
        groupId = group.id();
        inviteCode = group.inviteCode();
        groupService.join(friendId, inviteCode);
        groupService.join(leaverId, inviteCode);
        groupService.leave(groupId, leaverId);
    }

    @AfterEach
    void tearDown() {
        registry.all().forEach(session -> registry.unregister(session.getId()));
        for (String table : List.of("chat_message", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 현재_멤버의_모든_기기에_받는_사람_기준_isMine_으로_보내고_비멤버와_나간_멤버에게는_보내지_않는다() {
        FakeSession ownerPhone = connect(ownerId);
        FakeSession ownerTablet = connect(ownerId);
        FakeSession friend = connect(friendId);
        FakeSession stranger = connect(strangerId);
        FakeSession leaver = connect(leaverId);
        ChatMessageResponse sent = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.TEXT, "안녕", null));

        dispatcher.dispatch(ChatEvent.message(groupId, sent.id()));

        for (FakeSession session : List.of(ownerPhone, ownerTablet, friend)) {
            JsonNode received = session.single();
            assertThat(received.path("type").asString()).isEqualTo("MESSAGE");
            assertThat(received.path("groupId").asLong()).isEqualTo(groupId);
            assertThat(received.path("data").path("id").asLong()).isEqualTo(sent.id());
            assertThat(received.path("data").path("content").asString()).isEqualTo("안녕");
        }
        assertThat(ownerPhone.single().path("data").path("isMine").asBoolean()).isTrue();
        assertThat(ownerTablet.single().path("data").path("isMine").asBoolean()).isTrue();
        assertThat(friend.single().path("data").path("isMine").asBoolean()).isFalse();
        assertThat(stranger.messages).isEmpty();
        assertThat(leaver.messages).isEmpty();
    }

    @Test
    void MESSAGE_의_data_는_메시지_조회_API_항목과_같다() {
        FakeSession friend = connect(friendId);
        ChatMessageResponse sent = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.TEXT, "같은 모양", null));

        dispatcher.dispatch(ChatEvent.message(groupId, sent.id()));

        ChatMessageResponse apiItem = chatService.getMessages(groupId, friendId, null, null, 50).messages().stream()
                .filter(message -> message.id().equals(sent.id()))
                .findFirst().orElseThrow();
        assertThat(friend.single().path("data"))
                .isEqualTo(objectMapper.readTree(objectMapper.writeValueAsString(apiItem)));
    }

    @Test
    void 메시지_본문은_받는_사람_수와_상관없이_한_번만_조회한다() {
        ChatMessageResponse sent = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.TEXT, "한 번만", null));
        connect(ownerId);
        long oneRecipient = countQueries(() -> dispatcher.dispatch(ChatEvent.message(groupId, sent.id())));

        for (int i = 0; i < 5; i++) {
            Long member = newMember("extra" + i);
            groupService.join(member, inviteCode);
            connect(member);
            connect(member);
        }
        connect(friendId);
        long manyRecipients = countQueries(() -> dispatcher.dispatch(ChatEvent.message(groupId, sent.id())));

        assertThat(manyRecipients).isEqualTo(oneRecipient);
    }

    @Test
    void 연결이_없거나_그룹에_연결된_멤버가_없으면_메시지를_조회하지_않는다() {
        ChatMessageResponse sent = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.TEXT, "아무도 없음", null));
        assertThat(countQueries(() -> dispatcher.dispatch(ChatEvent.message(groupId, sent.id())))).isZero();

        FakeSession stranger = connect(strangerId);
        assertThat(countQueries(() -> dispatcher.dispatch(ChatEvent.message(groupId, sent.id())))).isEqualTo(1);
        assertThat(stranger.messages).isEmpty();
    }

    @Test
    void 살까말까_변경은_shouldIBuyId_만_보낸다() {
        FakeSession friend = connect(friendId);
        FakeSession stranger = connect(strangerId);

        dispatcher.dispatch(ChatEvent.shouldIBuyUpdated(groupId, 42L));

        JsonNode received = friend.single();
        assertThat(received.path("type").asString()).isEqualTo("SHOULD_I_BUY_UPDATED");
        assertThat(received.path("groupId").asLong()).isEqualTo(groupId);
        assertThat(received.path("data")).isEqualTo(objectMapper.readTree("{\"shouldIBuyId\":42}"));
        assertThat(stranger.messages).isEmpty();
    }

    @Test
    void 전송에_실패한_세션은_닫고_정리한다() throws Exception {
        FakeSession broken = connect(friendId);
        willAnswer(invocation -> {
            throw new java.io.IOException("broken pipe");
        }).given(broken.raw).sendMessage(any());

        dispatcher.dispatch(ChatEvent.shouldIBuyUpdated(groupId, 1L));

        assertThat(registry.sessionsOf(friendId)).isEmpty();
    }

    // ---- helpers ----

    private FakeSession connect(Long memberId) {
        FakeSession session = new FakeSession();
        registry.register(session.raw, memberId, Instant.now().plusSeconds(3600));
        return session;
    }

    private class FakeSession {
        final WebSocketSession raw = mock(WebSocketSession.class);
        final List<String> messages = new CopyOnWriteArrayList<>();

        FakeSession() {
            given(raw.getId()).willReturn("s" + SESSION_SEQ.incrementAndGet());
            given(raw.isOpen()).willReturn(true);
            try {
                willAnswer(invocation -> {
                    WebSocketMessage<?> message = invocation.getArgument(0);
                    if (message instanceof TextMessage text) {
                        messages.add(text.getPayload());
                    }
                    return null;
                }).given(raw).sendMessage(any());
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }

        JsonNode single() {
            assertThat(messages).hasSize(1);
            return objectMapper.readTree(messages.get(0));
        }
    }

    private Long newMember(String name) {
        return memberRepository.save(Member.create(Provider.KAKAO, name + System.nanoTime(), name, null)).getId();
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }
}
