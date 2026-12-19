package com.example.demo.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatSendType;
import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.ChatMessageService;
import com.example.demo.service.group.GroupService;
import com.example.demo.service.group.event.ChatEvent;
import com.example.demo.service.group.event.kafka.ChatKafkaListener;
import com.example.demo.service.group.realtime.ChatRealtimeDispatcher;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * CHAT_BROKER=kafka: 메시지 전송(커밋) → 카프카 발행(key=groupId, 값은 id 만) → 리스너 수신 → 웹소켓 전송 단계까지.
 */
@SpringBootTest(properties = {
        "chat.broker=kafka",
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "chat.kafka.partitions=1"
})
@EmbeddedKafka(partitions = 1, topics = "chat-message")
@DirtiesContext
class ChatKafkaIntegrationTest {

    private static final String TOPIC = "chat-message";

    @MockitoBean
    private ChatRealtimeDispatcher dispatcher;
    @Autowired
    private KafkaListenerEndpointRegistry listenerRegistry;
    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;
    @Autowired
    private ChatMessageService chatService;
    @Autowired
    private GroupService groupService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    private Long ownerId;
    private Long groupId;

    @BeforeEach
    void setUp() {
        // 최신 오프셋부터 읽으므로 파티션을 받은 뒤에 발행해야 한다
        ContainerTestUtils.waitForAssignment(listenerRegistry.getListenerContainer(ChatKafkaListener.LISTENER_ID), 1);
        ownerId = memberRepository.save(Member.create(Provider.KAKAO, "kafka" + System.nanoTime(), "카프카", null))
                .getId();
        groupId = groupService.create(ownerId, new GroupCreateRequest("카프카방", null)).id();
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("chat_message", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 커밋된_메시지가_카프카를_거쳐_리스너까지_전달되고_값에는_id_만_담긴다() {
        ChatMessageResponse sent = chatService.send(groupId, ownerId,
                new ChatMessageSendRequest(ChatSendType.TEXT, "본문은 카프카에 안 올라감", null));

        verify(dispatcher, timeout(15_000)).dispatch(ChatEvent.message(groupId, sent.id()));

        Map<String, Object> props = KafkaTestUtils.consumerProps(embeddedKafka, "verify-" + System.nanoTime(), false);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(),
                new StringDeserializer()).createConsumer()) {
            embeddedKafka.consumeFromAnEmbeddedTopic(consumer, TOPIC);
            ConsumerRecord<String, String> record = null;
            for (ConsumerRecord<String, String> candidate : KafkaTestUtils.getRecords(consumer)) {
                if (objectMapper.readTree(candidate.value()).path("id").asLong() == sent.id()) {
                    record = candidate;
                }
            }
            assertThat(record).isNotNull();
            assertThat(record.key()).isEqualTo(String.valueOf(groupId));
            JsonNode value = objectMapper.readTree(record.value());
            assertThat(value.propertyNames()).containsExactlyInAnyOrder("type", "groupId", "id");
            assertThat(value.path("type").asString()).isEqualTo("MESSAGE");
            assertThat(record.value()).doesNotContain("본문은");
        }
    }
}
