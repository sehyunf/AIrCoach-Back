package com.app.aircoachback.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 즐겨찾기 측정소 등록 요청 DTO.
 */
public record FavoriteLocationCreateRequest(
        @NotNull(message = "사용자 ID는 필수입니다.")
        Long userId,

        @NotBlank(message = "장소명은 필수입니다.")
        @Size(max = 100, message = "장소명은 100자를 초과할 수 없습니다.")
        String placeName,

        @NotBlank(message = "측정소명은 필수입니다.")
        @Size(max = 100, message = "측정소명은 100자를 초과할 수 없습니다.")
        String stationName
) {
}
