package com.app.aircoachback.service;

import com.app.aircoachback.dto.ActivityLogCreateRequest;
import com.app.aircoachback.dto.ActivityLogRatingRequest;
import com.app.aircoachback.dto.ActivityLogResponse;
import com.app.aircoachback.entity.ActivityLog;
import com.app.aircoachback.entity.User;
import com.app.aircoachback.repository.ActivityLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 야외 활동 및 AI 코칭 이력 관리 서비스.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;
    private final UserService userService;

    /**
     * 야외 활동 및 AI 코칭 이력을 저장합니다.
     */
    @Transactional
    public ActivityLogResponse createActivityLog(ActivityLogCreateRequest request) {
        User user = userService.getUserEntity(request.userId());
        BigDecimal ratingScore = request.ratingScore() != null
                ? BigDecimal.valueOf(request.ratingScore())
                : null;

        ActivityLog saved = activityLogRepository.save(
                ActivityLog.builder()
                        .user(user)
                        .activityType(request.activityType())
                        .airQualitySummary(request.airQualitySummary())
                        .aiRecommendation(request.aiRecommendation())
                        .aiFeedback(request.aiFeedback())
                        .ratingScore(ratingScore)
                        .build()
        );
        return toResponse(saved);
    }

    /**
     * 사용자의 야외 활동 이력을 최신순으로 조회합니다.
     */
    public List<ActivityLogResponse> getActivityLogsByUser(Long userId) {
        userService.getUserEntity(userId);
        return activityLogRepository.findAllByUserUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 저장된 활동 로그의 사용자 평점을 등록/수정합니다.
     */
    @Transactional
    public ActivityLogResponse updateRating(Long logId, Long userId, ActivityLogRatingRequest request) {
        ActivityLog log = activityLogRepository.findByLogIdAndUserUserId(logId, userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "활동 로그를 찾을 수 없습니다. logId=" + logId + ", userId=" + userId));
        log.updateRating(BigDecimal.valueOf(request.ratingScore()));
        return toResponse(log);
    }

    private ActivityLogResponse toResponse(ActivityLog log) {
        return new ActivityLogResponse(
                log.getLogId(),
                log.getUser().getUserId(),
                log.getActivityType(),
                log.getAirQualitySummary(),
                log.getAiRecommendation(),
                log.getAiFeedback(),
                log.getRatingScore() != null ? log.getRatingScore().doubleValue() : null,
                log.getCreatedAt()
        );
    }
}
