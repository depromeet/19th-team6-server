package com.example.demo.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.GroupService;
import com.example.demo.service.group.realtime.ChatSession;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 실제 서버(랜덤 포트)에 웹소켓으로 붙어서 인증 · 실시간 수신 · 토큰 만료 종료를 검증한다 (CHAT_BROKER=memory).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatWebSocketIntegrationTest {

    @LocalServerPort
    private int port;
    @Value("${jwt.secret}")
    private String jwtSecret;
    @Autowired
    private JwtProvider jwtProvider;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private GroupService groupService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    private final StandardWebSocketClient client = new StandardWebSocketClient();
    private Long ownerId;
    private Long friendId;
    private Long groupId;

    @BeforeEach
    void setUp() {
        ownerId = newMember("ws-owner");
        friendId = newMember("ws-friend");
        var group = groupService.create(ownerId, new GroupCreateRequest("실시간방", null));
        groupId = group.id();
        groupService.join(friendId, group.inviteCode());
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("chat_message", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 헤더가_없거나_토큰이_잘못됐거나_모르는_쿼리_파라미터면_401() {
        String token = jwtProvider.createAccessToken(friendId);

        assertUnauthorized(new WebSocketHttpHeaders(), "/ws");
        assertUnauthorized(bearer("not-a-jwt"), "/ws");
        assertUnauthorized(bearer(jwtProvider.createRefreshToken(friendId)), "/ws");
        assertUnauthorized(new WebSocketHttpHeaders(), "/ws?token=" + token);
    }

    @Test
    void 헤더가_없어도_access_token_쿼리_파라미터면_연결된다() throws Exception {
        String token = jwtProvider.createAccessToken(friendId);

        Client client = new Client();
        this.client.execute(client, new WebSocketHttpHeaders(), uri("/ws?access_token=" + token))
                .get(10, TimeUnit.SECONDS);

        assertThat(client.closed.isDone()).isFalse();
    }

    @Test
    void 보낸_메시지를_여러_기기가_받고_isMine_은_받는_사람_기준이다() throws Exception {
        Client ownerPhone = connect(jwtProvider.createAccessToken(ownerId));
        Client ownerTablet = connect(jwtProvider.createAccessToken(ownerId));
        Client friend = connect(jwtProvider.createAccessToken(friendId));

        RestClient.create("http://localhost:" + port).post()
                .uri("/api/v1/groups/{groupId}/messages", groupId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(ownerId))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"type\":\"TEXT\",\"content\":\"실시간 안녕\"}")
                .retrieve().toBodilessEntity();

        for (Client device : List.of(ownerPhone, ownerTablet)) {
            JsonNode received = device.next();
            assertThat(received.path("type").asString()).isEqualTo("MESSAGE");
            assertThat(received.path("data").path("content").asString()).isEqualTo("실시간 안녕");
            assertThat(received.path("data").path("isMine").asBoolean()).isTrue();
        }
        JsonNode received = friend.next();
        assertThat(received.path("groupId").asLong()).isEqualTo(groupId);
        assertThat(received.path("data").path("isMine").asBoolean()).isFalse();
        // 시각은 소수점 없이 +09:00 오프셋을 붙여 나간다
        assertThat(received.path("data").path("createdAt").asString())
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\+09:00");
    }

    @Test
    void 토큰이_만료되면_서버가_4401_로_연결을_끊는다() throws Exception {
        Instant now = Instant.now();
        String shortLived = Jwts.builder()
                .subject(String.valueOf(friendId))
                .claim("type", "ACCESS")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(2)))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();

        Client client = connect(shortLived);

        assertThat(client.closed.get(10, TimeUnit.SECONDS).getCode()).isEqualTo(ChatSession.TOKEN_EXPIRED.getCode());
    }

    // ---- helpers ----

    private void assertUnauthorized(WebSocketHttpHeaders headers, String path) {
        assertThatThrownBy(() -> client.execute(new TextWebSocketHandler(), headers, uri(path)).get(10, TimeUnit.SECONDS))
                .hasStackTraceContaining("401");
    }

    private Client connect(String token) throws Exception {
        Client handler = new Client();
        client.execute(handler, bearer(token), uri("/ws")).get(10, TimeUnit.SECONDS);
        return handler;
    }

    private URI uri(String path) {
        return URI.create("ws://localhost:" + port + path);
    }

    private static WebSocketHttpHeaders bearer(String token) {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        return headers;
    }

    private Long newMember(String name) {
        return memberRepository.save(Member.create(Provider.KAKAO, name + System.nanoTime(), name, null)).getId();
    }

    private class Client extends TextWebSocketHandler {
        final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        final CompletableFuture<CloseStatus> closed = new CompletableFuture<>();

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            messages.add(message.getPayload());
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            closed.complete(status);
        }

        JsonNode next() throws InterruptedException {
            String payload = messages.poll(10, TimeUnit.SECONDS);
            assertThat(payload).as("실시간 메시지 수신").isNotNull();
            return objectMapper.readTree(payload);
        }
    }
}
