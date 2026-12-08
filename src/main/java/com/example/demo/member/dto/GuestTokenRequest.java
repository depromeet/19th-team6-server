package com.example.demo.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GuestTokenRequest(
        @Schema(description = "iOS identifierForVendor", example = "6F9619FF-8B86-D011-B42D-00C04FC964FF")
        @NotBlank(message = "deviceId는 필수입니다.")
        @Size(max = 255, message = "deviceId는 255자 이하여야 합니다.")
        String deviceId
) {
}
