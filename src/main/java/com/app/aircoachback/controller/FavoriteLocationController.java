package com.app.aircoachback.controller;

import com.app.aircoachback.dto.FavoriteLocationCreateRequest;
import com.app.aircoachback.dto.FavoriteLocationResponse;
import com.app.aircoachback.service.FavoriteLocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 즐겨찾기 측정소 등록/조회/삭제 API 컨트롤러.
 */
@Tag(name = "즐겨찾기 측정소", description = "사용자 즐겨찾기 측정소 등록·조회·삭제 API")
@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteLocationController {

    private final FavoriteLocationService favoriteLocationService;

    @Operation(summary = "즐겨찾기 측정소 등록", description = "사용자의 즐겨찾기 측정소를 등록합니다.")
    @PostMapping
    public ResponseEntity<Map<String, Object>> addFavoriteStation(
            @Valid @RequestBody FavoriteLocationCreateRequest request
    ) {
        FavoriteLocationResponse favorite = favoriteLocationService.addFavorite(request);
        return ControllerResponseHelper.created(
                "즐겨찾기 측정소 등록이 완료되었습니다.",
                "favorite",
                favorite
        );
    }

    @Operation(summary = "즐겨찾기 측정소 목록 조회", description = "사용자 ID 기준으로 즐겨찾기 측정소 목록을 조회합니다.")
    @GetMapping("/{userId}")
    public ResponseEntity<Map<String, Object>> listFavoriteStations(@PathVariable Long userId) {
        List<FavoriteLocationResponse> favorites = favoriteLocationService.getFavoritesByUser(userId);
        return ControllerResponseHelper.okList(
                "즐겨찾기 측정소 조회 성공",
                "favorites",
                favorites
        );
    }

    @Operation(summary = "즐겨찾기 측정소 삭제", description = "즐겨찾기 측정소를 삭제합니다.")
    @DeleteMapping("/{locationId}")
    public ResponseEntity<Map<String, Object>> removeFavoriteStation(
            @PathVariable Long locationId,
            @RequestParam Long userId
    ) {
        favoriteLocationService.deleteFavorite(locationId, userId);
        return ControllerResponseHelper.ok(
                "즐겨찾기 측정소가 삭제되었습니다.",
                "locationId",
                locationId
        );
    }
}
