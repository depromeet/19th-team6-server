package com.example.demo.controller.group;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.group.GroupDetailResponse;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupMemberResponse;
import com.example.demo.dto.group.GroupSettingsRequest;
import com.example.demo.dto.group.GroupSettingsResponse;
import com.example.demo.dto.group.GroupUpdateRequest;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.group.GroupService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = GroupController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class GroupControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final GroupDetailResponse DETAIL = new GroupDetailResponse(1L, "우리의 절약방", null, "SAVE4821", 1,
            List.of(new GroupMemberResponse(MEMBER_ID, "뭉치", null, true)), new GroupSettingsResponse(true, true));

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private GroupService groupService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/groups"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(groupService);
    }

    @Test
    void 방_만들기() throws Exception {
        given(groupService.create(eq(MEMBER_ID), any())).willReturn(DETAIL);

        mockMvc.perform(auth(post("/api/v1/groups")).content("{\"name\":\"우리의 절약방\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inviteCode").value("SAVE4821"))
                .andExpect(jsonPath("$.data.members[0].isMe").value(true));
    }

    @Test
    void 방_이름이_비었거나_20자를_넘으면_400() throws Exception {
        mockMvc.perform(auth(post("/api/v1/groups")).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(post("/api/v1/groups")).content("{\"name\":\"" + "가".repeat(21) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(patch("/api/v1/groups/1")).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(groupService);
    }

    @Test
    void 없는_초대코드는_404_이미_멤버면_409() throws Exception {
        given(groupService.join(MEMBER_ID, "NOPE0000"))
                .willThrow(new BusinessException(GroupErrorCode.INVITE_CODE_NOT_FOUND));
        given(groupService.join(MEMBER_ID, "SAVE4821"))
                .willThrow(new BusinessException(GroupErrorCode.ALREADY_GROUP_MEMBER));

        mockMvc.perform(auth(post("/api/v1/groups/join")).content("{\"inviteCode\":\"NOPE0000\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("G003"))
                .andExpect(jsonPath("$.message").value("없는 초대코드예요"));
        mockMvc.perform(auth(post("/api/v1/groups/join")).content("{\"inviteCode\":\"SAVE4821\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("G004"));
    }

    @Test
    void 목록_필터_기본값은_ALL_잘못된_값은_400() throws Exception {
        given(groupService.getGroups(MEMBER_ID, GroupFilter.ALL)).willReturn(List.of());

        mockMvc.perform(auth(get("/api/v1/groups")))
                .andExpect(status().isOk());
        verify(groupService).getGroups(MEMBER_ID, GroupFilter.ALL);

        mockMvc.perform(auth(get("/api/v1/groups").param("filter", "VOTING")))
                .andExpect(status().isOk());
        verify(groupService).getGroups(MEMBER_ID, GroupFilter.VOTING);

        mockMvc.perform(auth(get("/api/v1/groups").param("filter", "NOPE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 멤버가_아니면_403() throws Exception {
        given(groupService.getDetail(1L, MEMBER_ID)).willThrow(new BusinessException(GroupErrorCode.NOT_GROUP_MEMBER));

        mockMvc.perform(auth(get("/api/v1/groups/1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("G002"));
    }

    @Test
    void 썸네일을_null로_보내면_기본으로_되돌린다() throws Exception {
        given(groupService.update(eq(1L), eq(MEMBER_ID), any())).willReturn(DETAIL);

        mockMvc.perform(auth(patch("/api/v1/groups/1")).content("{\"name\":\"새 방\",\"thumbnailUrl\":null}"))
                .andExpect(status().isOk());
        verify(groupService).update(1L, MEMBER_ID, new GroupUpdateRequest("새 방", null));
    }

    @Test
    void 설정은_보낸_값만_전달된다() throws Exception {
        given(groupService.updateSettings(eq(1L), eq(MEMBER_ID), any()))
                .willReturn(new GroupSettingsResponse(false, true));

        mockMvc.perform(auth(patch("/api/v1/groups/1/settings")).content("{\"notificationEnabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notificationEnabled").value(false));
        verify(groupService).updateSettings(1L, MEMBER_ID, new GroupSettingsRequest(false, null));
    }

    @Test
    void 나가기() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/groups/1/members/me")))
                .andExpect(status().isOk());
        verify(groupService).leave(1L, MEMBER_ID);

        willThrow(new BusinessException(GroupErrorCode.NOT_GROUP_MEMBER)).given(groupService).leave(2L, MEMBER_ID);
        mockMvc.perform(auth(delete("/api/v1/groups/2/members/me")))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
