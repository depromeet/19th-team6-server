package com.example.demo.client.apple;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.math.BigInteger;
import java.net.http.HttpClient;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Apple 공개키(JWKS)를 조회해 kid → RSA 공개키 맵으로 변환한다.
 * 캐싱은 {@link AppleTokenVerifier} 가 담당한다.
 */
@Slf4j
@Component
public class AppleJwksClient {

    private static final String RSA = "RSA";

    private final RestClient restClient;
    private final String keysUri;

    public AppleJwksClient(AppleProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
        this.keysUri = properties.keysUri();
    }

    public Map<String, RSAPublicKey> fetchKeys() {
        AppleJwksResponse response;
        try {
            response = restClient.get()
                    .uri(keysUri)
                    .retrieve()
                    .body(AppleJwksResponse.class);
        } catch (RestClientResponseException e) {
            log.error("Apple JWKS API error: status={}", e.getStatusCode());
            throw new BusinessException(AuthErrorCode.APPLE_API_ERROR);
        } catch (RestClientException e) {
            log.error("Apple JWKS API call failed", e);
            throw new BusinessException(AuthErrorCode.APPLE_API_ERROR);
        }

        if (response == null || response.keys() == null || response.keys().isEmpty()) {
            log.error("Apple JWKS response has no keys");
            throw new BusinessException(AuthErrorCode.APPLE_API_ERROR);
        }

        Map<String, RSAPublicKey> keys = new HashMap<>();
        for (AppleJwksResponse.Key key : response.keys()) {
            if (!RSA.equals(key.kty()) || key.kid() == null || key.n() == null || key.e() == null) {
                continue;
            }
            try {
                keys.put(key.kid(), toPublicKey(key.n(), key.e()));
            } catch (GeneralSecurityException | IllegalArgumentException e) {
                log.warn("Skip malformed Apple JWK: kid={}", key.kid());
            }
        }

        if (keys.isEmpty()) {
            log.error("Apple JWKS response has no usable RSA keys");
            throw new BusinessException(AuthErrorCode.APPLE_API_ERROR);
        }
        return Map.copyOf(keys);
    }

    private RSAPublicKey toPublicKey(String n, String e) throws GeneralSecurityException {
        Base64.Decoder decoder = Base64.getUrlDecoder();
        BigInteger modulus = new BigInteger(1, decoder.decode(n));
        BigInteger exponent = new BigInteger(1, decoder.decode(e));
        return (RSAPublicKey) KeyFactory.getInstance(RSA).generatePublic(new RSAPublicKeySpec(modulus, exponent));
    }
}
