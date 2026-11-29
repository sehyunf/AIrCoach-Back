package com.app.aircoachback.controller;

import com.app.aircoachback.dto.CoachingRequest;
import com.app.aircoachback.dto.CoachingResponse;
import com.app.aircoachback.service.CoachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 실시간 대기질 기반 AI 야외 활동 코칭 API 컨트롤러.
 */
@Tag(name = "AI 코칭", description = "실시간 대기질 기반 AI 야외 활동 코칭 진단 API")
@RestController
@RequestMapping("/api/coaching")
@RequiredArgsConstructor
public class CoachingController {

    private final CoachingService coachingService;

    @Operation(summary = "AI 야외 활동 진단", description = "측정소 실시간 대기질과 민감군 정보로 야외 활동 추천/주의/비추천을 진단합니다.")
    @PostMapping("/diagnose")
    public ResponseEntity<Map<String, Object>> diagnoseOutdoorActivity(
            @Valid @RequestBody CoachingRequest request
    ) {
        CoachingResponse diagnosis = coachingService.diagnose(request);
        return ControllerResponseHelper.ok(
                "AI 야외 활동 코칭 진단이 완료되었습니다.",
                "coaching",
                diagnosis
        );
    }
}
