package com.app.aircoachback.service;

import com.app.aircoachback.dto.AirQualityResponse;
import com.app.aircoachback.dto.NearbyStationResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 에어코리아 공공데이터 API 조회 및 안전 파싱 서비스.
 */
@Slf4j
@Service
public class AirQualityService {

    private static final String SUCCESS_RESULT_CODE = "00";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String airQualityBaseUrl;
    private final String airQualityServiceKey;
    private final String stationLocationBaseUrl;
    private final String stationLocationServiceKey;

    public AirQualityService(
            @Qualifier("airKoreaRestClient") RestClient restClient,
            ObjectMapper objectMapper,
            @Value("${external.airkorea.base-url}") String airQualityBaseUrl,
            @Value("${external.airkorea.service-key}") String airQualityServiceKey,
            @Value("${external.airkorealoc.base-url}") String stationLocationBaseUrl,
            @Value("${external.airkorealoc.service-key}") String stationLocationServiceKey
    ) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.airQualityBaseUrl = airQualityBaseUrl;
        this.airQualityServiceKey = airQualityServiceKey;
        this.stationLocationBaseUrl = stationLocationBaseUrl;
        this.stationLocationServiceKey = stationLocationServiceKey;
    }

    /**
     * 측정소별 실시간 대기질 정보를 조회하고 핵심 필드를 안전하게 파싱합니다.
     */
    public AirQualityResponse getRealtimeAirQuality(String stationName) {
        if (!StringUtils.hasText(stationName)) {
            throw new IllegalArgumentException("측정소명은 필수입니다.");
        }

        URI uri = UriComponentsBuilder
                .fromUriString(airQualityBaseUrl + "/getMsrstnAcctoRltmMesureDnsty")
                .queryParam("serviceKey", resolveEncodedServiceKey(airQualityServiceKey))
                .queryParam("returnType", "json")
                .queryParam("numOfRows", 1)
                .queryParam("pageNo", 1)
                .queryParam("stationName", encodeQueryParam(stationName))
                .queryParam("dataTerm", "DAILY")
                .queryParam("ver", "1.3")
                .build(true)
                .toUri();

        String rawResponse = executeGet(uri, "실시간 측정정보 조회");
        JsonNode items = extractAirKoreaItems(rawResponse, "실시간 측정정보 조회");
        if (items.isEmpty()) {
            throw new IllegalStateException("해당 측정소의 실시간 대기질 데이터가 없습니다: " + stationName);
        }

        JsonNode item = items.get(0);
        return new AirQualityResponse(
                stationName,
                textOrNull(item, "dataTime"),
                parseInteger(item, "pm10Value"),
                parseInteger(item, "pm25Value"),
                parseDouble(item, "o3Value"),
                parseInteger(item, "khaiValue"),
                textOrNull(item, "khaiGrade")
        );
    }

    /**
     * TM 좌표 기준 근접 측정소 목록을 조회합니다.
     */
    public List<NearbyStationResponse> getNearbyStations(double tmX, double tmY) {
        URI uri = UriComponentsBuilder
                .fromUriString(stationLocationBaseUrl + "/getNearbyMsrstnList")
                .queryParam("serviceKey", resolveEncodedServiceKey(stationLocationServiceKey))
                .queryParam("returnType", "json")
                .queryParam("tmX", tmX)
                .queryParam("tmY", tmY)
                .build(true)
                .toUri();

        String rawResponse = executeGet(uri, "근접 측정소 목록 조회");
        JsonNode items = extractAirKoreaItems(rawResponse, "근접 측정소 목록 조회");

        List<NearbyStationResponse> stations = new ArrayList<>();
        for (JsonNode item : items) {
            stations.add(new NearbyStationResponse(
                    textOrNull(item, "stationName"),
                    textOrNull(item, "addr"),
                    parseDouble(item, "tm")
            ));
        }
        return stations;
    }

    private String executeGet(URI uri, String apiName) {
        try {
            String body = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(String.class);
            if (!StringUtils.hasText(body)) {
                throw new IllegalStateException(apiName + " 응답이 비어 있습니다.");
            }
            return body;
        } catch (Exception ex) {
            log.error("에어코리아 API 호출 실패 - {}: {}", apiName, ex.getMessage());
            throw new IllegalStateException("에어코리아 " + apiName + " 중 오류가 발생했습니다.", ex);
        }
    }

    private JsonNode extractAirKoreaItems(String rawResponse, String apiName) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode responseNode = root.path("response");
            JsonNode headerNode = responseNode.path("header");
            String resultCode = textOrNull(headerNode, "resultCode");
            if (resultCode != null && !SUCCESS_RESULT_CODE.equals(resultCode)) {
                String resultMsg = textOrNull(headerNode, "resultMsg");
                throw new IllegalStateException(
                        apiName + " API 오류 (code=" + resultCode + ", msg=" + resultMsg + ")");
            }

            JsonNode itemsNode = responseNode.path("body").path("items");
            if (!itemsNode.isArray()) {
                return objectMapper.createArrayNode();
            }
            return itemsNode;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("에어코리아 응답 파싱 실패 - {}: {}", apiName, ex.getMessage());
            throw new IllegalStateException("에어코리아 " + apiName + " 응답 파싱에 실패했습니다.", ex);
        }
    }

    /**
     * 에어코리아 인증키를 단일 퍼센트 인코딩 형태로 정규화합니다.
     * UriComponentsBuilder.encode()는 RFC 3986 쿼리 허용 문자인 '+', '/'를 인코딩하지 않아
     * 공공데이터포털에서 SERVICE_KEY_IS_NOT_REGISTERED_ERROR가 발생할 수 있으므로
     * build(true)와 함께 명시적 단일 인코딩을 적용합니다.
     */
    private String resolveEncodedServiceKey(String rawKey) {
        if (!StringUtils.hasText(rawKey)) {
            throw new IllegalStateException("에어코리아 API 인증키가 설정되지 않았습니다.");
        }
        String decodedKey = rawKey.contains("%")
                ? UriUtils.decode(rawKey, StandardCharsets.UTF_8)
                : rawKey;
        return encodeQueryParam(decodedKey);
    }

    private String encodeQueryParam(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String textOrNull(JsonNode node, String fieldName) {
        JsonNode field = node.path(fieldName);
        if (field.isMissingNode() || field.isNull()) {
            return null;
        }
        String text = field.asString("").trim();
        return text.isEmpty() || "-".equals(text) ? null : text;
    }

    private Integer parseInteger(JsonNode node, String fieldName) {
        String text = textOrNull(node, fieldName);
        if (text == null) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            log.debug("에어코리아 정수 필드 파싱 불가 ({}={})", fieldName, text);
            return null;
        }
    }

    private Double parseDouble(JsonNode node, String fieldName) {
        String text = textOrNull(node, fieldName);
        if (text == null) {
            return null;
        }
        try {
            return Double.valueOf(text);
        } catch (NumberFormatException ex) {
            log.debug("에어코리아 실수 필드 파싱 불가 ({}={})", fieldName, text);
            return null;
        }
    }
}
