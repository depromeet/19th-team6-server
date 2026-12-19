package com.example.demo.realtime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.GroupService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * CHAT_BROKER=kafka 인데 브로커가 꺼져 있어도 서버는 뜨고, 메시지 전송 API 는 성공한다 (발행 실패는 로그만).
 */
@SpringBootTest(properties = {
        "chat.broker=kafka",
        "spring.kafka.bootstrap-servers=localhost:1"
})
@AutoConfigureMockMvc
@DirtiesContext
class ChatKafkaBrokerDownTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private GroupService groupService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        for (String table : List.of("chat_message", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 브로커가_꺼져_있어도_기동하고_전송_API_는_성공한다() throws Exception {
        Long memberId = memberRepository.save(Member.create(Provider.KAKAO, "down" + System.nanoTime(), "다운", null))
                .getId();
        Long groupId = groupService.create(memberId, new GroupCreateRequest("장애방", null)).id();

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/groups/{groupId}/messages", groupId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(memberId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TEXT\",\"content\":\"장애 중 " + i + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content").value("장애 중 " + i));
        }
    }
}
