package com.example.demo.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.member.dto.GuestTokenResponse;
import com.example.demo.member.entity.Provider;
import com.example.demo.member.repository.MemberRepository;
import com.example.demo.member.service.MemberService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class MemberApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    @DisplayName("같은 deviceId 로 두 번 호출하면 같은 memberId 를 반환하고, 두 번째는 isNewMember=false")
    void issueGuestToken_sameDeviceId_returnsSameMember() throws Exception {
        String deviceId = UUID.randomUUID().toString();

        JsonNode first = postGuest(deviceId);
        JsonNode second = postGuest(deviceId);

        assertThat(first.get("success").asBoolean()).isTrue();
        assertThat(first.get("data").get("isNewMember").asBoolean()).isTrue();
        assertThat(second.get("data").get("isNewMember").asBoolean()).isFalse();
        assertThat(second.get("data").get("memberId").asLong())
                .isEqualTo(first.get("data").get("memberId").asLong());
        assertThat(second.get("data").get("accessToken").asString()).isNotBlank();
        assertThat(memberRepository.findByProviderAndProviderId(Provider.GUEST, deviceId)).isPresent();
    }

    @Test
    @DisplayName("deviceId 가 비어 있으면 400 + 공통 에러 포맷")
    void issueGuestToken_blankDeviceId_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/members/guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("COMMON400"));
    }

    @Test
    @DisplayName("같은 deviceId 로 동시에 요청해도 회원은 하나만 생성된다")
    void issueGuestToken_concurrentRequests_createsOneMember() throws Exception {
        String deviceId = UUID.randomUUID().toString();
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(1);

        List<Future<GuestTokenResponse>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            Callable<GuestTokenResponse> task = () -> {
                ready.await();
                return memberService.issueGuestToken(deviceId);
            };
            futures.add(executor.submit(task));
        }
        ready.countDown();

        List<GuestTokenResponse> results = new ArrayList<>();
        for (Future<GuestTokenResponse> future : futures) {
            results.add(future.get());
        }
        executor.shutdown();

        Set<Long> memberIds = results.stream().map(GuestTokenResponse::memberId).collect(Collectors.toSet());
        assertThat(memberIds).hasSize(1);
        assertThat(results.stream().filter(GuestTokenResponse::isNewMember).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("토큰 없이 /me 호출하면 401 + 공통 에러 포맷")
    void getMe_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("AUTH401"))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    @DisplayName("잘못된 토큰으로 /me 호출하면 401")
    void getMe_withInvalidToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/members/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH401"));
    }

    @Test
    @DisplayName("발급받은 토큰으로 /me 호출하면 200 + memberId, nickname")
    void getMe_withToken_returns200() throws Exception {
        JsonNode guest = postGuest(UUID.randomUUID().toString());
        long memberId = guest.get("data").get("memberId").asLong();
        String accessToken = guest.get("data").get("accessToken").asString();

        mockMvc.perform(get("/api/v1/members/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.memberId").value(memberId))
                .andExpect(jsonPath("$.data.nickname").value(matchesPattern("게스트\\d{4}")));
    }

    private JsonNode postGuest(String deviceId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/members/guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DeviceIdBody(deviceId))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private record DeviceIdBody(String deviceId) {
    }
}
