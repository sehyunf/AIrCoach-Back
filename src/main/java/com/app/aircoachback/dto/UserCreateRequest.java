package com.app.aircoachback.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 사용자 생성 요청 DTO.
 */
public record UserCreateRequest(
        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "올바른 이메일 형식이 아닙니다.")
        @Size(max = 100, message = "이메일은 100자를 초과할 수 없습니다.")
        String email,

        @NotBlank(message = "닉네임은 필수입니다.")
        @Size(max = 50, message = "닉네임은 50자를 초과할 수 없습니다.")
        String nickname,

        @NotBlank(message = "민감군 구분은 필수입니다.")
        @Pattern(
                regexp = "^(GENERAL|SENSITIVE|ATHLETE|CHILD_ELDERLY)$",
                message = "민감군 구분은 GENERAL, SENSITIVE, ATHLETE, CHILD_ELDERLY 중 하나여야 합니다."
        )
        String sensitivityGroup,

        Boolean alertEnabled
) {
}
