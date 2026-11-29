package com.app.aircoachback.repository;

import com.app.aircoachback.entity.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 야외 활동 로그(ACTIVITY_LOG) 데이터 접근 리포지토리.
 */
public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    List<ActivityLog> findAllByUserUserIdOrderByCreatedAtDesc(Long userId);

    Optional<ActivityLog> findByLogIdAndUserUserId(Long logId, Long userId);
}
