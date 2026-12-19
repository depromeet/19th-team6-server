package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 내역마다 보낼 그룹을 고른다. 그룹마다 담긴 내역을 카드 1개로 묶어 보낸다. */
public record TransactionShareRequest(
        @Schema(description = "공유할 내역과 보낼 그룹 (1~20개)")
        @NotEmpty(message = "공유할 내역을 골라 주세요.")
        @Size(max = 20, message = "한 번에 최대 20건까지 공유할 수 있어요.")
        List<@Valid @NotNull Item> items
) {

    public record Item(
            @Schema(description = "내 지출 내역 id", example = "100")
            @NotNull(message = "내역 id 를 입력해 주세요.")
            Long transactionId,

            @Schema(description = "보낼 그룹 id (1개 이상, 모두 내 그룹)", example = "[1, 2]")
            @NotEmpty(message = "보낼 그룹을 골라 주세요.")
            List<@NotNull Long> groupIds
    ) {
    }
}
