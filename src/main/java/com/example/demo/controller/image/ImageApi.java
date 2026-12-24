package com.example.demo.controller.image;

import com.example.demo.dto.image.PresignedUrlRequest;
import com.example.demo.dto.image.PresignedUrlResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Image", description = "사진 업로드 API (S3 presigned URL)")
public interface ImageApi {

    @Operation(summary = "사진 업로드 URL 발급", description = """
            사진 1~3장을 S3 에 바로 올릴 PUT presigned URL 을 요청 순서대로 발급합니다 (5분 만료).

            **앱 흐름**
            1. 이 API 를 호출합니다 (purpose + 각 사진의 contentType · size).
            2. 각 uploadUrl 로 사진을 `PUT` 합니다. 요청 때 보낸 `Content-Type` · 크기(`Content-Length`) 그대로 보내야 하고, \
            다르면 S3 가 403 으로 거절합니다.
            3. 받은 imageUrl 들을 살까말까 상품 · 댓글 imageUrls, 채팅 이미지 메시지 imageUrl 에 넣어 요청합니다.

            사진을 바꾸려면 새로 올리고 imageUrls 만 교체합니다.
            글 · 댓글 · 채팅에는 이 API 로 받은 주소(image.public-base-url 로 시작)만 넣을 수 있습니다.

            - 형식: image/jpeg, image/png, image/heic, image/webp
            - 크기: 1바이트 ~ 10MB
            - 키: {purpose 소문자}/{memberId}/{yyyy/MM/dd}/{UUID}.{확장자} (날짜는 한국 시간)
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "발급 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "C001 purpose 누락 · 잘못된 값 / 사진 0장 · 4장 이상 / 지원하지 않는 형식 / 크기 0 · 10MB 초과",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "인증 실패",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                    description = "I001 서버에 업로드 버킷이 설정되지 않음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<PresignedUrlResponse>> createPresignedUrls(Long memberId, PresignedUrlRequest request);
}
