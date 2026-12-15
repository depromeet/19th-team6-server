package com.example.demo.client.kakao;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.net.http.HttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 카카오 액세스 토큰으로 카카오 사용자 정보를 조회한다.
 */
@Slf4j
@Component
public class KakaoApiClient {

    private static final String BEARER_PREFIX = "Bearer ";

    private final RestClient restClient;
    private final String userInfoUri;

    public KakaoApiClient(KakaoProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
        this.userInfoUri = properties.userInfoUri();
    }

    public KakaoUserResponse getUserInfo(String kakaoAccessToken) {
        KakaoUserResponse response;
        try {
            response = restClient.get()
                    .uri(userInfoUri)
                    .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + kakaoAccessToken)
                    .retrieve()
                    .body(KakaoUserResponse.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)) {
                throw new BusinessException(AuthErrorCode.INVALID_KAKAO_TOKEN);
            }
            log.error("Kakao user info API error: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(AuthErrorCode.KAKAO_API_ERROR);
        } catch (RestClientException e) {
            log.error("Kakao user info API call failed", e);
            throw new BusinessException(AuthErrorCode.KAKAO_API_ERROR);
        }

        if (response == null || response.id() == null) {
            throw new BusinessException(AuthErrorCode.KAKAO_API_ERROR);
        }
        return response;
    }
}
