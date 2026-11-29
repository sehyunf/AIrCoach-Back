package com.app.aircoachback.dto;

import java.time.LocalDateTime;

/**
 * 사용자 조회 응답 DTO.
 */
public record UserResponse(
        Long userId,
        String email,
        String nickname,
        String sensitivityGroup,
        Boolean alertEnabled,
        LocalDateTime createdAt
) {
}
