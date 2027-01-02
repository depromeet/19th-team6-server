package com.example.demo.controller.report;

import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.report.ReportRequest;
import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.exception.report.ReportErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.report.ReportService;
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

@WebMvcTest(controllers = ReportController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class ReportControllerTest {

    private static final long MEMBER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ReportService reportService;

    @Test
    void 신고는_서비스로_전달된다() throws Exception {
        mockMvc.perform(auth(post("/api/v1/reports"))
                        .content("{\"targetType\":\"SHOULD_I_BUY_COMMENT\",\"targetId\":3,\"reason\":\"FALSE_INFO\"}"))
                .andExpect(status().isOk());
        verify(reportService).report(MEMBER_ID,
                new ReportRequest(ReportTargetType.SHOULD_I_BUY_COMMENT, 3L, ReportReason.FALSE_INFO));
    }

    @Test
    void 새_신고_사유도_받는다() throws Exception {
        for (ReportReason reason : List.of(ReportReason.SUSPICIOUS_LINK, ReportReason.INAPPROPRIATE_PHOTO,
                ReportReason.HARASSMENT, ReportReason.HATE)) {
            mockMvc.perform(auth(post("/api/v1/reports"))
                            .content("{\"targetType\":\"COMMUNITY_POST\",\"targetId\":1,\"reason\":\"" + reason + "\"}"))
                    .andExpect(status().isOk());
            verify(reportService).report(MEMBER_ID, new ReportRequest(ReportTargetType.COMMUNITY_POST, 1L, reason));
        }
    }

    @Test
    void 요청_검증() throws Exception {
        for (String body : List.of(
                "{\"targetId\":1,\"reason\":\"AD\"}",
                "{\"targetType\":\"COMMUNITY_POST\",\"reason\":\"AD\"}",
                "{\"targetType\":\"COMMUNITY_POST\",\"targetId\":1}",
                "{\"targetType\":\"GROUP\",\"targetId\":1,\"reason\":\"AD\"}",
                "{\"targetType\":\"COMMUNITY_POST\",\"targetId\":1,\"reason\":\"BORING\"}")) {
            mockMvc.perform(auth(post("/api/v1/reports")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(reportService);
    }

    @Test
    void 서비스_오류_매핑() throws Exception {
        ReportRequest own = new ReportRequest(ReportTargetType.COMMUNITY_POST, 1L, ReportReason.AD);
        ReportRequest duplicate = new ReportRequest(ReportTargetType.COMMUNITY_POST, 2L, ReportReason.AD);
        ReportRequest missing = new ReportRequest(ReportTargetType.COMMUNITY_POST, 3L, ReportReason.AD);
        willThrow(new BusinessException(ReportErrorCode.CANNOT_REPORT_OWN)).given(reportService).report(MEMBER_ID, own);
        willThrow(new BusinessException(ReportErrorCode.ALREADY_REPORTED)).given(reportService)
                .report(MEMBER_ID, duplicate);
        willThrow(new BusinessException(ReportErrorCode.REPORT_TARGET_NOT_FOUND)).given(reportService)
                .report(MEMBER_ID, missing);

        perform(1).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("R002"));
        perform(2).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("R003"));
        perform(3).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("R001"));
    }

    private org.springframework.test.web.servlet.ResultActions perform(long targetId) throws Exception {
        return mockMvc.perform(auth(post("/api/v1/reports"))
                .content("{\"targetType\":\"COMMUNITY_POST\",\"targetId\":" + targetId + ",\"reason\":\"AD\"}"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
