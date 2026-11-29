package com.app.aircoachback.controller;

import com.app.aircoachback.dto.ActivityLogCreateRequest;
import com.app.aircoachback.dto.ActivityLogRatingRequest;
import com.app.aircoachback.dto.ActivityLogResponse;
import com.app.aircoachback.service.ActivityLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 야외 활동 및 AI 코칭 이력 관리 API 컨트롤러.
 */
@Tag(name = "활동 로그", description = "야외 활동 코칭 이력 저장·조회 및 평점 등록 API")
@RestController
@RequestMapping("/api/activity-logs")
@RequiredArgsConstructor
public class ActivityLogController {

    private final ActivityLogService activityLogService;

    @Operation(summary = "활동 로그 저장", description = "야외 활동 및 AI 코칭 진단 결과를 저장합니다.")
    @PostMapping
    public ResponseEntity<Map<String, Object>> recordActivityLog(
            @Valid @RequestBody ActivityLogCreateRequest request
    ) {
        ActivityLogResponse saved = activityLogService.createActivityLog(request);
        return ControllerResponseHelper.created(
                "야외 활동 로그 저장이 완료되었습니다.",
                "activityLog",
                saved
        );
    }

    @Operation(summary = "사용자 활동 로그 조회", description = "사용자 ID 기준으로 활동 로그 목록을 최신순 조회합니다.")
    @GetMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> listUserActivityLogs(@PathVariable Long userId) {
        List<ActivityLogResponse> logs = activityLogService.getActivityLogsByUser(userId);
        return ControllerResponseHelper.okList(
                "야외 활동 로그 조회 성공",
                "activityLogs",
                logs
        );
    }

    @Operation(summary = "활동 로그 평점 등록", description = "활동 로그에 0.0~5.0 평점을 등록하거나 수정합니다.")
    @PatchMapping("/{logId}/rating")
    public ResponseEntity<Map<String, Object>> rateActivityLog(
            @PathVariable Long logId,
            @RequestParam Long userId,
            @Valid @RequestBody ActivityLogRatingRequest request
    ) {
        ActivityLogResponse updated = activityLogService.updateRating(logId, userId, request);
        return ControllerResponseHelper.ok(
                "활동 로그 평점이 반영되었습니다.",
                "activityLog",
                updated
        );
    }
}
