package com.app.aircoachback.dto;

/**
 * AI 야외 활동 코칭 진단 응답 DTO.
 */
public record CoachingResponse(
        String stationName,
        String activityType,
        String sensitivityGroup,
        String recommendation,
        String feedback,
        String airQualitySummary,
        AirQualityResponse airQuality
) {
}
