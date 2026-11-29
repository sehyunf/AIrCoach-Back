package com.app.aircoachback.controller;

import com.app.aircoachback.dto.AirQualityResponse;
import com.app.aircoachback.dto.NearbyStationResponse;
import com.app.aircoachback.service.AirQualityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 에어코리아 실시간 대기질 및 근접 측정소 조회 API 컨트롤러.
 */
@Tag(name = "대기질", description = "에어코리아 실시간 측정정보 및 근접 측정소 조회 API")
@RestController
@RequestMapping("/api/air-quality")
@RequiredArgsConstructor
public class AirQualityController {

    private final AirQualityService airQualityService;

    @Operation(summary = "측정소 실시간 대기질 조회", description = "측정소명 기준으로 PM10, PM2.5, O3, 통합대기환경지수를 조회합니다.")
    @GetMapping("/realtime")
    public ResponseEntity<Map<String, Object>> fetchRealtimeByStation(
            @RequestParam @NotBlank(message = "측정소명은 필수입니다.") String stationName
    ) {
        AirQualityResponse airQuality = airQualityService.getRealtimeAirQuality(stationName);
        return ControllerResponseHelper.ok(
                "실시간 대기질 조회 성공",
                "airQuality",
                airQuality
        );
    }

    @Operation(summary = "근접 측정소 목록 조회", description = "TM 좌표(tmX, tmY) 기준 가까운 측정소 목록을 조회합니다.")
    @GetMapping("/nearby")
    public ResponseEntity<Map<String, Object>> fetchNearbyStations(
            @RequestParam double tmX,
            @RequestParam double tmY
    ) {
        List<NearbyStationResponse> stations = airQualityService.getNearbyStations(tmX, tmY);
        return ControllerResponseHelper.okList(
                "근접 측정소 목록 조회 성공",
                "stations",
                stations
        );
    }
}
