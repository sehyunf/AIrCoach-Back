package com.app.aircoachback.dto;

import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 전역 예외 처리 표준 응답 DTO.
 */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors
) {

    public static ErrorResponse of(HttpStatus status, String code, String message, String path) {
        return of(status, code, message, path, List.of());
    }

    public static ErrorResponse of(
            HttpStatus status,
            String code,
            String message,
            String path,
            List<FieldErrorDetail> fieldErrors
    ) {
        return new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path,
                fieldErrors != null ? fieldErrors : List.of()
        );
    }

    /**
     * 입력값 검증 실패 필드 상세 정보.
     */
    public record FieldErrorDetail(String field, String message) {
    }
}
