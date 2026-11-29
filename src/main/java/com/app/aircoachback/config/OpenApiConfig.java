package com.app.aircoachback.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI 3 문서 메타데이터 설정.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI airCoachOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AIrCoach Backend API")
                        .version("v1")
                        .description("실시간 대기질 조회 및 AI 맞춤형 야외 활동 코칭 백엔드 API 문서"));
    }
}
