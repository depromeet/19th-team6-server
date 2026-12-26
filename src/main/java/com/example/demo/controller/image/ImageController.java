package com.example.demo.controller.image;

import com.example.demo.dto.image.PresignedUrlRequest;
import com.example.demo.dto.image.PresignedUrlResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.image.ImageUploadService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/images")
@RequiredArgsConstructor
public class ImageController implements ImageApi {

    private final ImageUploadService imageUploadService;

    @PostMapping("/presigned-urls")
    @Override
    public ApiResponse<List<PresignedUrlResponse>> createPresignedUrls(@LoginMember Long memberId,
                                                                       @Valid @RequestBody PresignedUrlRequest request) {
        return ApiResponse.success(imageUploadService.createPresignedUrls(memberId, request));
    }
}
