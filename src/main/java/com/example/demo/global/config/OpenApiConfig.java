package com.example.demo.global.config;

import com.example.demo.global.security.LoginMember;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.time.LocalDateTime;
import org.springframework.context.annotation.Bean;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH_SCHEME = "bearerAuth";
    static final String DATE_TIME_EXAMPLE = "2027-01-20T04:48:05+09:00";

    static {
        // @LoginMember Long memberId 는 토큰에서 주입되므로 Swagger 요청 파라미터에서 숨긴다
        SpringDocUtils.getConfig().addAnnotationsToIgnore(LoginMember.class);
        // LocalDateTime 은 Asia/Seoul 오프셋을 붙여 소수점 없이 내보내므로 (LocalDateTimeJsonSerializer) 예시도 같은 형식으로
        SpringDocUtils.getConfig().replaceWithSchema(LocalDateTime.class,
                new StringSchema().format("date-time").example(DATE_TIME_EXAMPLE));
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(apiInfo())
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components().addSecuritySchemes(BEARER_AUTH_SCHEME, bearerAuthScheme()));
    }

    private Info apiInfo() {
        return new Info()
                .title("19th Team6 API")
                .description("살까 말까 고민하고, 소비를 가볍게 기록하는 소셜 가계부 서버 API 문서")
                .version("v1");
    }

    private SecurityScheme bearerAuthScheme() {
        return new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT");
    }
}
