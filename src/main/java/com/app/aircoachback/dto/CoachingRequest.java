package com.app.aircoachback.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * AI 야외 활동 코칭 진단 요청 DTO.
 */
public record CoachingRequest(
        Long userId,

        @NotBlank(message = "측정소명은 필수입니다.")
        @Size(max = 100, message = "측정소명은 100자를 초과할 수 없습니다.")
        String stationName,

        @NotBlank(message = "활동 유형은 필수입니다.")
        @Size(max = 50, message = "활동 유형은 50자를 초과할 수 없습니다.")
        String activityType,

        @Pattern(
                regexp = "^(GENERAL|SENSITIVE|ATHLETE|CHILD_ELDERLY)$",
                message = "민감군 구분은 GENERAL, SENSITIVE, ATHLETE, CHILD_ELDERLY 중 하나여야 합니다."
        )
        String sensitivityGroup
) {
}
