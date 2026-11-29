package com.app.aircoachback.dto;

/**
 * 실시간 대기질 측정 정보 응답 DTO (에어코리아 파싱 결과).
 */
public record AirQualityResponse(
        String stationName,
        String dataTime,
        Integer pm10Value,
        Integer pm25Value,
        Double o3Value,
        Integer khaiValue,
        String khaiGrade
) {
}
