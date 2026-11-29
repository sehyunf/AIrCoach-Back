package com.app.aircoachback.service;

import com.app.aircoachback.dto.FavoriteLocationCreateRequest;
import com.app.aircoachback.dto.FavoriteLocationResponse;
import com.app.aircoachback.entity.FavoriteLocation;
import com.app.aircoachback.entity.User;
import com.app.aircoachback.repository.FavoriteLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 사용자 즐겨찾기 측정소 관리 서비스.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FavoriteLocationService {

    private final FavoriteLocationRepository favoriteLocationRepository;
    private final UserService userService;

    /**
     * 사용자의 즐겨찾기 측정소를 등록합니다.
     */
    @Transactional
    public FavoriteLocationResponse addFavorite(FavoriteLocationCreateRequest request) {
        User user = userService.getUserEntity(request.userId());
        if (favoriteLocationRepository.existsByUserUserIdAndStationName(user.getUserId(), request.stationName())) {
            throw new IllegalArgumentException("이미 즐겨찾기에 등록된 측정소입니다: " + request.stationName());
        }

        FavoriteLocation saved = favoriteLocationRepository.save(
                FavoriteLocation.builder()
                        .user(user)
                        .placeName(request.placeName())
                        .stationName(request.stationName())
                        .build()
        );
        return toResponse(saved);
    }

    /**
     * 사용자의 즐겨찾기 측정소 목록을 최신순으로 조회합니다.
     */
    public List<FavoriteLocationResponse> getFavoritesByUser(Long userId) {
        userService.getUserEntity(userId);
        return favoriteLocationRepository.findAllByUserUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * 사용자의 즐겨찾기 측정소를 삭제합니다.
     */
    @Transactional
    public void deleteFavorite(Long locationId, Long userId) {
        FavoriteLocation favorite = favoriteLocationRepository.findByLocationIdAndUserUserId(locationId, userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "즐겨찾기 측정소를 찾을 수 없습니다. locationId=" + locationId + ", userId=" + userId));
        favoriteLocationRepository.delete(favorite);
    }

    private FavoriteLocationResponse toResponse(FavoriteLocation location) {
        return new FavoriteLocationResponse(
                location.getLocationId(),
                location.getUser().getUserId(),
                location.getPlaceName(),
                location.getStationName(),
                location.getCreatedAt()
        );
    }
}
