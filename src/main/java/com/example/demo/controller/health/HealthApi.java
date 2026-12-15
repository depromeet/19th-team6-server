package com.example.demo.controller.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Health", description = "서버 상태 확인 API")
public interface HealthApi {

    @Operation(summary = "헬스체크", description = "서버가 정상적으로 동작하는지 확인합니다.")
    String health();
}
