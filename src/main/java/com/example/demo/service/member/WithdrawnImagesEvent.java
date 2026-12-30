package com.example.demo.service.member;

import java.util.List;

/** 탈퇴한 회원이 올린 사진의 S3 키. 탈퇴 트랜잭션이 커밋된 뒤 지운다. */
public record WithdrawnImagesEvent(List<String> keys) {

    public WithdrawnImagesEvent {
        keys = List.copyOf(keys);
    }
}
