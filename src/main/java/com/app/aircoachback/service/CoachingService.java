package com.app.aircoachback.service;

import com.app.aircoachback.dto.AirQualityResponse;
import com.app.aircoachback.dto.CoachingRequest;
import com.app.aircoachback.dto.CoachingResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 실시간 대기질 기반 AI 야외 활동 코칭 진단 서비스.
 */
@Slf4j
@Service
public class CoachingService {

    private static final String DEFAULT_SENSITIVITY_GROUP = "GENERAL";
    private static final String RECOMMENDED = "RECOMMENDED";
    private static final String CAUTION = "CAUTION";
    private static final String NOT_RECOMMENDED = "NOT_RECOMMENDED";
    private static final Set<String> VALID_RECOMMENDATIONS = Set.of(RECOMMENDED, CAUTION, NOT_RECOMMENDED);

    private final AirQualityService airQualityService;
    private final UserService userService;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String aiBaseUrl;
    private final String aiApiKey;
    private final String aiModel;
    private final String aiFallbackModel;

    public CoachingService(
            AirQualityService airQualityService,
            UserService userService,
            RestClient restClient,
            ObjectMapper objectMapper,
            String aiBaseUrl,
            String aiApiKey,
            String aiModel
    ) {
        this(airQualityService, userService, restClient, objectMapper, aiBaseUrl, aiApiKey, aiModel, "");
    }

    @Autowired
    public CoachingService(
            AirQualityService airQualityService,
            UserService userService,
            @Qualifier("aiRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            @Value("${external.ai.base-url}") String aiBaseUrl,
            @Value("${external.ai.api-key}") String aiApiKey,
            @Value("${external.ai.model}") String aiModel,
            @Value("${external.ai.fallback-model:}") String aiFallbackModel
    ) {
        this.airQualityService = airQualityService;
        this.userService = userService;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.aiBaseUrl = aiBaseUrl != null ? aiBaseUrl.trim() : "";
        this.aiApiKey = aiApiKey != null ? aiApiKey.trim() : "";
        this.aiModel = aiModel != null ? aiModel.trim() : "";
        this.aiFallbackModel = aiFallbackModel != null ? aiFallbackModel.trim() : "";
    }

    /**
     * 실시간 대기질과 사용자 민감군 정보를 바탕으로 야외 활동 코칭 진단을 생성합니다.
     */
    public CoachingResponse diagnose(CoachingRequest request) {
        String sensitivityGroup = resolveSensitivityGroup(request);
        AirQualityResponse airQuality = airQualityService.getRealtimeAirQuality(request.stationName());
        String airQualitySummary = formatAirQualitySummary(airQuality);

        AiDiagnosisResult diagnosis = requestAiDiagnosis(request, sensitivityGroup, airQuality, airQualitySummary);

        return new CoachingResponse(
                request.stationName(),
                request.activityType(),
                sensitivityGroup,
                diagnosis.recommendation(),
                diagnosis.feedback(),
                airQualitySummary,
                airQuality
        );
    }

    private String resolveSensitivityGroup(CoachingRequest request) {
        if (StringUtils.hasText(request.sensitivityGroup())) {
            return request.sensitivityGroup();
        }
        if (request.userId() != null) {
            return userService.getUserEntity(request.userId()).getSensitivityGroup();
        }
        return DEFAULT_SENSITIVITY_GROUP;
    }

    private AiDiagnosisResult requestAiDiagnosis(
            CoachingRequest request,
            String sensitivityGroup,
            AirQualityResponse airQuality,
            String airQualitySummary
    ) {
        String fallbackRecommendation = evaluateBaselineRecommendation(airQuality, sensitivityGroup);

        if (!StringUtils.hasText(aiApiKey)) {
            log.warn("AI API 키가 비어 있어 규칙 기반 기본 진단을 반환합니다.");
            return new AiDiagnosisResult(
                    fallbackRecommendation,
                    buildFallbackFeedback(fallbackRecommendation, request.activityType(), airQualitySummary)
            );
        }

        String endpoint = aiBaseUrl.endsWith("/")
                ? aiBaseUrl + "chat/completions"
                : aiBaseUrl + "/chat/completions";

        String userPrompt = buildUserPrompt(request, sensitivityGroup, airQuality, airQualitySummary);
        List<String> candidateModels = resolveCandidateModels();
        Exception lastException = null;

        for (String model : candidateModels) {
            try {
                String rawResponse = executeAiCompletion(endpoint, model, userPrompt);
                return parseAiDiagnosis(rawResponse, fallbackRecommendation, request.activityType(), airQualitySummary);
            } catch (Exception ex) {
                lastException = ex;
                log.warn("생성형 AI 호출 실패 (model={}): {}", model, describeError(ex));
            }
        }

        log.warn("생성형 AI 호출 실패로 규칙 기반 진단을 반환합니다: {}",
                lastException != null ? describeError(lastException) : "사용 가능한 AI 모델이 설정되지 않았습니다.");
        return new AiDiagnosisResult(
                fallbackRecommendation,
                buildFallbackFeedback(fallbackRecommendation, request.activityType(), airQualitySummary)
        );
    }

    private List<String> resolveCandidateModels() {
        List<String> models = new ArrayList<>(2);
        if (StringUtils.hasText(aiModel)) {
            models.add(aiModel);
        }
        if (StringUtils.hasText(aiFallbackModel) && !aiFallbackModel.equals(aiModel)) {
            models.add(aiFallbackModel);
        }
        return models;
    }

    private String executeAiCompletion(String endpoint, String model, String userPrompt) {
        Map<String, Object> payload = Map.of(
                "model", model,
                "temperature", 0.3,
                "messages", List.of(
                        Map.of(
                                "role", "system",
                                "content", """
                                        당신은 실시간 대기질 기반 야외 활동 코치 AIrCoach입니다.
                                        반드시 JSON 객체 형식으로만 응답하세요.
                                        형식: {"recommendation":"RECOMMENDED|CAUTION|NOT_RECOMMENDED","feedback":"한국어 코칭 조언(2~3문장)"}
                                        """
                        ),
                        Map.of(
                                "role", "user",
                                "content", userPrompt
                        )
                )
        );

        byte[] rawBytes = restClient.post()
                .uri(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + aiApiKey)
                .body(payload)
                .retrieve()
                .body(byte[].class);

        return rawBytes != null ? new String(rawBytes, StandardCharsets.UTF_8) : "";
    }

    private String describeError(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        if (root != ex) {
            return String.format("%s (원인: %s: %s)", ex.getMessage(), root.getClass().getSimpleName(), root.getMessage());
        }
        return ex.getMessage();
    }

    private String buildUserPrompt(
            CoachingRequest request,
            String sensitivityGroup,
            AirQualityResponse airQuality,
            String airQualitySummary
    ) {
        return String.format(
                """
                측정소: %s
                측정시각: %s
                활동유형: %s
                사용자민감군: %s
                대기질요약: %s
                세부수치: PM10=%s, PM2.5=%s, O3=%s, KHAI=%s (등급=%s)
                위 정보를 바탕으로 야외 활동 적합 여부(RECOMMENDED, CAUTION, NOT_RECOMMENDED)와 맞춤형 행동 지침을 작성해 주세요.
                """,
                request.stationName(),
                nullSafe(airQuality.dataTime()),
                request.activityType(),
                sensitivityGroup,
                airQualitySummary,
                nullSafe(airQuality.pm10Value()),
                nullSafe(airQuality.pm25Value()),
                nullSafe(airQuality.o3Value()),
                nullSafe(airQuality.khaiValue()),
                nullSafe(airQuality.khaiGrade())
        );
    }

    private AiDiagnosisResult parseAiDiagnosis(
            String rawResponse,
            String fallbackRecommendation,
            String activityType,
            String airQualitySummary
    ) {
        if (!StringUtils.hasText(rawResponse)) {
            return new AiDiagnosisResult(
                    fallbackRecommendation,
                    buildFallbackFeedback(fallbackRecommendation, activityType, airQualitySummary)
            );
        }

        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            String content = root.path("choices").path(0).path("message").path("content").asString("");
            String cleanedJson = stripCodeFence(content);
            JsonNode resultNode = objectMapper.readTree(cleanedJson);

            String rawRecommendation = resultNode.path("recommendation").asString("").trim().toUpperCase();
            String recommendation = VALID_RECOMMENDATIONS.contains(rawRecommendation)
                    ? rawRecommendation
                    : fallbackRecommendation;

            String feedback = resultNode.path("feedback").asString("").trim();
            if (!StringUtils.hasText(feedback)) {
                feedback = buildFallbackFeedback(recommendation, activityType, airQualitySummary);
            }
            return new AiDiagnosisResult(recommendation, feedback);
        } catch (Exception ex) {
            log.warn("AI 응답 JSON 파싱 실패로 기본 진단을 반환합니다: {}", ex.getMessage());
            return new AiDiagnosisResult(
                    fallbackRecommendation,
                    buildFallbackFeedback(fallbackRecommendation, activityType, airQualitySummary)
            );
        }
    }

    private String stripCodeFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        int firstBrace = trimmed.indexOf('{');
        int lastBrace = trimmed.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1).trim();
        }
        return trimmed;
    }

    private String evaluateBaselineRecommendation(AirQualityResponse airQuality, String sensitivityGroup) {
        int pm10 = airQuality.pm10Value() != null ? airQuality.pm10Value() : 0;
        int pm25 = airQuality.pm25Value() != null ? airQuality.pm25Value() : 0;
        double o3 = airQuality.o3Value() != null ? airQuality.o3Value() : 0.0;
        boolean sensitiveUser = !"GENERAL".equalsIgnoreCase(sensitivityGroup);

        if (pm10 > 150 || pm25 > 75 || o3 >= 0.15) {
            return NOT_RECOMMENDED;
        }
        if (sensitiveUser && (pm10 > 80 || pm25 > 35 || o3 >= 0.09)) {
            return NOT_RECOMMENDED;
        }
        if (pm10 > 80 || pm25 > 35 || o3 >= 0.09 || (sensitiveUser && (pm10 > 50 || pm25 > 25))) {
            return CAUTION;
        }
        return RECOMMENDED;
    }

    private String formatAirQualitySummary(AirQualityResponse airQuality) {
        return String.format(
                "PM10 %s㎍/㎥, PM2.5 %s㎍/㎥, O3 %sppm, 통합지수 %s(등급 %s)",
                nullSafe(airQuality.pm10Value()),
                nullSafe(airQuality.pm25Value()),
                nullSafe(airQuality.o3Value()),
                nullSafe(airQuality.khaiValue()),
                nullSafe(airQuality.khaiGrade())
        );
    }

    private String buildFallbackFeedback(String recommendation, String activityType, String airQualitySummary) {
        return switch (recommendation) {
            case NOT_RECOMMENDED -> String.format(
                    "현재 대기질(%s)이 좋지 않아 %s 등 야외 활동을 자제하고 실내 활동을 권장합니다.",
                    airQualitySummary, activityType);
            case CAUTION -> String.format(
                    "현재 대기질(%s)에 주의가 필요합니다. %s 시 강도와 시간을 줄이고 마스크 착용을 고려하세요.",
                    airQualitySummary, activityType);
            default -> String.format(
                    "현재 대기질(%s)이 양호하여 %s 활동을 진행하기 좋습니다. 수분 섭취와 함께 안전하게 활동하세요.",
                    airQualitySummary, activityType);
        };
    }

    private String nullSafe(Object value) {
        return value != null ? String.valueOf(value) : "-";
    }

    private record AiDiagnosisResult(String recommendation, String feedback) {
    }
}
