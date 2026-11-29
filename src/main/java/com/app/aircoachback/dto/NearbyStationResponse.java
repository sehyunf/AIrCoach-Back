package com.app.aircoachback.dto;

/**
 * 근접 측정소 정보 응답 DTO.
 */
public record NearbyStationResponse(
        String stationName,
        String addr,
        Double tmDistance
) {
}
