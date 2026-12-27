package com.example.demo.dto.member;

import com.example.demo.entity.withdrawal.WithdrawalReason;
import com.example.demo.entity.withdrawal.WithdrawalReasonType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record WithdrawalRequest(
        @Schema(description = """
                탈퇴 사유 (0개 이상, 생략 가능): TOO_TEDIOUS(기록이 번거로워요) / NOT_USEFUL(도움이 안 돼요) /
                OTHER_APP(다른 앱을 쓸래요) / ETC(기타)""", example = "[\"TOO_TEDIOUS\", \"ETC\"]", nullable = true)
        List<@NotNull(message = "탈퇴 사유를 확인해 주세요.") WithdrawalReasonType> reasons,

        @Schema(description = "하고 싶은 말 (0~500자, 생략 가능)", example = "잘 썼어요.", nullable = true)
        @Size(max = WithdrawalReason.MAX_CONTENT_LENGTH, message = "내용은 최대 500자까지 입력할 수 있어요.")
        String content
) {

    public static WithdrawalRequest empty() {
        return new WithdrawalRequest(null, null);
    }

    public List<WithdrawalReasonType> reasonsOrEmpty() {
        return reasons == null ? List.of() : reasons;
    }
}
