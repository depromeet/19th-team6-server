package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ChatTransactionShareRequest(
        @Schema(description = "공유할 내 지출 내역 id (1~20건, 중복은 하나로)", example = "[100, 101]")
        @NotEmpty(message = "공유할 내역을 골라 주세요.")
        @Size(max = 20, message = "한 번에 최대 20건까지 공유할 수 있어요.")
        List<@NotNull Long> transactionIds
) {
}
