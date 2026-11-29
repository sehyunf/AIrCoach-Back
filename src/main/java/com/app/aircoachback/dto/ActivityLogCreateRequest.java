package com.app.aircoachback.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 야외 활동 로그 저장 요청 DTO.
 */
public record ActivityLogCreateRequest(
        @NotNull(message = "사용자 ID는 필수입니다.")
        Long userId,

        @NotBlank(message = "활동 유형은 필수입니다.")
        @Size(max = 50, message = "활동 유형은 50자를 초과할 수 없습니다.")
        String activityType,

        @NotBlank(message = "대기질 요약 정보는 필수입니다.")
        @Size(max = 255, message = "대기질 요약 정보는 255자를 초과할 수 없습니다.")
        String airQualitySummary,

        @NotBlank(message = "AI 추천 판정은 필수입니다.")
        @Pattern(
                regexp = "^(RECOMMENDED|CAUTION|NOT_RECOMMENDED)$",
                message = "AI 추천 판정은 RECOMMENDED, CAUTION, NOT_RECOMMENDED 중 하나여야 합니다."
        )
        String aiRecommendation,

        @NotBlank(message = "AI 피드백 내용은 필수입니다.")
        String aiFeedback,

        @DecimalMin(value = "0.0", message = "평점은 0.0 이상이어야 합니다.")
        @DecimalMax(value = "5.0", message = "평점은 5.0 이하여야 합니다.")
        Double ratingScore
) {
}
