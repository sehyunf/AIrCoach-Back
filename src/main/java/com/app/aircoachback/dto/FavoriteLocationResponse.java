package com.app.aircoachback.dto;

import java.time.LocalDateTime;

/**
 * 즐겨찾기 측정소 조회 응답 DTO.
 */
public record FavoriteLocationResponse(
        Long locationId,
        Long userId,
        String placeName,
        String stationName,
        LocalDateTime createdAt
) {
}
