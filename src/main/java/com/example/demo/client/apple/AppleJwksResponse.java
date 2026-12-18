package com.example.demo.client.apple;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Apple 공개키 조회(GET https://appleid.apple.com/auth/keys) 응답.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AppleJwksResponse(List<Key> keys) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Key(String kty, String kid, String use, String alg, String n, String e) {
    }
}
