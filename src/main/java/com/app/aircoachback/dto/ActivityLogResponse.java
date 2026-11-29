package com.app.aircoachback.dto;

import java.time.LocalDateTime;

/**
 * 야외 활동 로그 조회 응답 DTO.
 */
public record ActivityLogResponse(
        Long logId,
        Long userId,
        String activityType,
        String airQualitySummary,
        String aiRecommendation,
        String aiFeedback,
        Double ratingScore,
        LocalDateTime createdAt
) {
}
