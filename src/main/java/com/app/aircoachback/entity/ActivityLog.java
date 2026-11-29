package com.app.aircoachback.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 야외 활동 및 AI 코칭 로그 엔티티 (ACTIVITY_LOG 테이블에 매핑).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "ACTIVITY_LOG")
@SequenceGenerator(
        name = "seq_activity_log_gen",
        sequenceName = "SEQ_ACTIVITY_LOG",
        allocationSize = 1
)
public class ActivityLog extends BaseTimeEntity {

    private static final BigDecimal MIN_RATING = BigDecimal.ZERO;
    private static final BigDecimal MAX_RATING = new BigDecimal("5.0");

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_activity_log_gen")
    @Column(name = "log_id")
    private Long logId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "activity_type", nullable = false)
    private String activityType;

    @Column(name = "air_quality_summary", nullable = false)
    private String airQualitySummary;

    @Column(name = "ai_recommendation", nullable = false)
    private String aiRecommendation;

    @Lob
    @Column(name = "ai_feedback", nullable = false)
    private String aiFeedback;

    @Column(name = "rating_score")
    private BigDecimal ratingScore;

    @Builder
    public ActivityLog(
            User user,
            String activityType,
            String airQualitySummary,
            String aiRecommendation,
            String aiFeedback,
            BigDecimal ratingScore
    ) {
        validateRating(ratingScore);
        this.user = user;
        this.activityType = activityType;
        this.airQualitySummary = airQualitySummary;
        this.aiRecommendation = aiRecommendation;
        this.aiFeedback = aiFeedback;
        this.ratingScore = ratingScore;
    }

    /**
     * 활동 로그 평점을 등록/수정합니다. (0.0 ~ 5.0)
     */
    public void updateRating(BigDecimal ratingScore) {
        if (ratingScore == null) {
            throw new IllegalArgumentException("평점은 null일 수 없습니다.");
        }
        validateRating(ratingScore);
        this.ratingScore = ratingScore;
    }

    private void validateRating(BigDecimal score) {
        if (score != null && (score.compareTo(MIN_RATING) < 0 || score.compareTo(MAX_RATING) > 0)) {
            throw new IllegalArgumentException("평점은 0.0에서 5.0 사이여야 합니다.");
        }
    }
}
