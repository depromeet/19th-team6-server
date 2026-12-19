package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record GroupDailyExpenseResponse(
        @Schema(description = "날짜", example = "2026-12-20")
        LocalDate date,
        @Schema(description = "오늘인지 (한국 시간)", example = "true")
        boolean isToday,
        @Schema(description = "멤버별 지출. 지출 많은 순, 기록 없는 멤버는 맨 뒤. 일일소비 공유를 끈 멤버와 그날 이후에 들어온 멤버는 빠진다")
        List<GroupMemberExpenseResponse> members
) {
}
