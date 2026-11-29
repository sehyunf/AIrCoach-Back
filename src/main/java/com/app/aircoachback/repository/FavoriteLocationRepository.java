package com.app.aircoachback.repository;

import com.app.aircoachback.entity.FavoriteLocation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 즐겨찾기 측정소(FAVORITE_LOCATION) 데이터 접근 리포지토리.
 */
public interface FavoriteLocationRepository extends JpaRepository<FavoriteLocation, Long> {

    List<FavoriteLocation> findAllByUserUserIdOrderByCreatedAtDesc(Long userId);

    Optional<FavoriteLocation> findByLocationIdAndUserUserId(Long locationId, Long userId);

    boolean existsByUserUserIdAndStationName(Long userId, String stationName);
}
