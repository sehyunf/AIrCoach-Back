package com.app.aircoachback.controller;

import com.app.aircoachback.dto.UserCreateRequest;
import com.app.aircoachback.dto.UserResponse;
import com.app.aircoachback.dto.UserUpdateRequest;
import com.app.aircoachback.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 에어코치 사용자 계정 및 민감군 프로필 API 컨트롤러.
 */
@Tag(name = "사용자", description = "에어코치 회원 등록·조회·수정·삭제 API")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class AirCoachAccountController {

    private final UserService userService;

    @Operation(summary = "회원 등록", description = "에어코치 신규 사용자를 등록합니다.")
    @PostMapping
    public ResponseEntity<Map<String, Object>> enrollMember(
            @Valid @RequestBody UserCreateRequest request
    ) {
        UserResponse member = userService.createUser(request);
        return ControllerResponseHelper.created("에어코치 회원 등록 완료", "user", member);
    }

    @Operation(summary = "회원 조회", description = "사용자 ID로 회원 정보를 조회합니다.")
    @GetMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> loadMemberProfile(@PathVariable Long userId) {
        UserResponse member = userService.getUser(userId);
        return ControllerResponseHelper.ok("에어코치 회원 조회 성공", "user", member);
    }

    @Operation(summary = "회원 정보 수정", description = "닉네임, 민감군, 알림 설정을 수정합니다.")
    @PutMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> updateMemberProfile(
            @PathVariable Long userId,
            @Valid @RequestBody UserUpdateRequest request
    ) {
        UserResponse updated = userService.updateUser(userId, request);
        return ControllerResponseHelper.ok("에어코치 회원 정보 수정 완료", "user", updated);
    }

    @Operation(summary = "회원 삭제", description = "사용자 계정을 삭제합니다.")
    @DeleteMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> withdrawMember(@PathVariable Long userId) {
        userService.removeAccount(userId);
        return ControllerResponseHelper.ok("에어코치 회원 삭제 완료", "userId", userId);
    }
}
