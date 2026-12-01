package com.app.aircoachback.service;

import com.app.aircoachback.dto.AirQualityResponse;
import com.app.aircoachback.dto.CoachingRequest;
import com.app.aircoachback.dto.CoachingResponse;
import com.app.aircoachback.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class CoachingServiceTest {

    private static final String AI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai/";
    private static final String EXPECTED_ENDPOINT = AI_BASE_URL + "chat/completions";
    private static final String TEST_API_KEY = "test-gemini-api-key";
    private static final String TEST_MODEL = "gemini-3.1-flash-lite";
    private static final String TEST_FALLBACK_MODEL = "gemini-flash-lite-latest";

    @Mock
    private AirQualityService airQualityService;

    @Mock
    private UserService userService;

    @Test
    void diagnose_callsGeminiOpenAiEndpointWithConfiguredModelAndParsesJsonResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "종로구", "2026-11-30 14:00", 31, 10, 0.007, 68, "2"
        );
        when(airQualityService.getRealtimeAirQuality("종로구")).thenReturn(airQuality);

        String aiResponse = """
                {
                  "id": "2QQNa5CoI-Kx1e8PitLGyAc",
                  "object": "chat.completion",
                  "model": "gemini-3.8-flash",
                  "choices": [
                    {
                      "index": 0,
                      "finish_reason": "stop",
                      "message": {
                        "role": "assistant",
                        "content": "{\\"recommendation\\":\\"RECOMMENDED\\",\\"feedback\\":\\"미세먼지와 초미세먼지 농도 모두 양호하여 야외 러닝을 즐기기에 적합합니다. 충분한 수분 섭취와 준비운동을 권장합니다.\\"}",
                        "extra_content": {
                          "google": {
                            "thought_signature": "dummy-signature"
                          }
                        }
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TEST_API_KEY))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.model").value(TEST_MODEL))
                .andExpect(jsonPath("$.temperature").value(0.3))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andRespond(withSuccess(aiResponse, MediaType.APPLICATION_JSON));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "종로구", "러닝", "GENERAL"));

        server.verify();
        assertThat(response.stationName()).isEqualTo("종로구");
        assertThat(response.activityType()).isEqualTo("러닝");
        assertThat(response.sensitivityGroup()).isEqualTo("GENERAL");
        assertThat(response.recommendation()).isEqualTo("RECOMMENDED");
        assertThat(response.feedback()).contains("야외 러닝을 즐기기에 적합합니다");
        assertThat(response.airQuality()).isEqualTo(airQuality);
    }

    @Test
    void diagnose_parsesMarkdownCodeFencedJsonResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "강남구", "2026-11-30 14:00", 85, 40, 0.05, 110, "3"
        );
        when(airQualityService.getRealtimeAirQuality("강남구")).thenReturn(airQuality);

        String aiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "```json\\n{\\"recommendation\\":\\"CAUTION\\",\\"feedback\\":\\"초미세먼지가 다소 높으니 짧은 산책만 권장하며 보건용 마스크를 착용하세요.\\"}\\n```"
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(aiResponse, MediaType.APPLICATION_JSON));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "강남구", "산책", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("CAUTION");
        assertThat(response.feedback()).contains("보건용 마스크");
    }

    @Test
    void diagnose_fallsBackToRuleBasedDiagnosisWhenAiReturns404ModelNotFound() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "종로구", "2026-11-30 14:00", 31, 10, 0.007, 68, "2"
        );
        when(airQualityService.getRealtimeAirQuality("종로구")).thenReturn(airQuality);

        String modelNotFoundError = """
                [{
                  "error": {
                    "code": 404,
                    "message": "This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.8-flash for the latest features and improvements.",
                    "status": "NOT_FOUND"
                  }
                }]
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("gemini-2.5-flash"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(modelNotFoundError));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                "gemini-2.5-flash"
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "종로구", "러닝", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("RECOMMENDED");
        assertThat(response.feedback()).contains("현재 대기질(").contains("러닝");
    }

    @Test
    void diagnose_fallsBackWithoutCallingExternalApiWhenApiKeyIsBlank() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "마포구", "2026-11-30 14:00", 160, 80, 0.04, 180, "4"
        );
        when(airQualityService.getRealtimeAirQuality("마포구")).thenReturn(airQuality);

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                "   ",
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "마포구", "자전거", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("NOT_RECOMMENDED");
        assertThat(response.feedback()).contains("실내 활동을 권장합니다");
    }

    @Test
    void diagnose_resolvesSensitivityGroupFromUserAndAppliesSensitiveThresholdsOnFallback() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "송파구", "2026-11-30 14:00", 90, 20, 0.03, 95, "3"
        );
        User sensitiveUser = User.builder()
                .email("sensitive@example.com")
                .nickname("민감사용자")
                .sensitivityGroup("SENSITIVE")
                .alertEnabled("Y")
                .build();

        when(userService.getUserEntity(1L)).thenReturn(sensitiveUser);
        when(airQualityService.getRealtimeAirQuality("송파구")).thenReturn(airQuality);

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                "",
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(1L, "송파구", "산책", null));

        server.verify();
        assertThat(response.sensitivityGroup()).isEqualTo("SENSITIVE");
        assertThat(response.recommendation()).isEqualTo("NOT_RECOMMENDED");
    }

    @Test
    void diagnose_fallsBackToBaselineRecommendationWhenAiReturnsUnknownRecommendation() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "종로구", "2026-11-30 14:00", 90, 20, 0.03, 95, "3"
        );
        when(airQualityService.getRealtimeAirQuality("종로구")).thenReturn(airQuality);

        String aiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "{\\"recommendation\\":\\"INVALID_VALUE\\",\\"feedback\\":\\"야외 활동 시 강도를 조절하고 수분을 보충하세요.\\"}"
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(aiResponse, MediaType.APPLICATION_JSON));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "종로구", "조깅", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("CAUTION");
        assertThat(response.feedback()).isEqualTo("야외 활동 시 강도를 조절하고 수분을 보충하세요.");
    }

    @Test
    void diagnose_parsesJsonEvenWhenResponseContentTypeIsOctetStream() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "종로구", "2026-11-30 14:00", 31, 10, 0.007, 68, "2"
        );
        when(airQualityService.getRealtimeAirQuality("종로구")).thenReturn(airQuality);

        String aiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "{\\"recommendation\\":\\"RECOMMENDED\\",\\"feedback\\":\\"공기가 쾌적해 야외 러닝에 적합합니다.\\"}"
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(aiResponse, MediaType.APPLICATION_OCTET_STREAM));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                TEST_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "종로구", "러닝", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("RECOMMENDED");
        assertThat(response.feedback()).isEqualTo("공기가 쾌적해 야외 러닝에 적합합니다.");
    }

    @Test
    void diagnose_retriesWithFallbackModelWhenPrimaryModelReturns503() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        AirQualityResponse airQuality = new AirQualityResponse(
                "종로구", "2026-11-30 14:00", 31, 10, 0.007, 68, "2"
        );
        when(airQualityService.getRealtimeAirQuality("종로구")).thenReturn(airQuality);

        String unavailableError = """
                [{
                  "error": {
                    "code": 503,
                    "message": "This model is currently experiencing high demand.",
                    "status": "UNAVAILABLE"
                  }
                }]
                """;

        String fallbackAiResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "role": "assistant",
                        "content": "{\\"recommendation\\":\\"RECOMMENDED\\",\\"feedback\\":\\"보조 모델에서 생성한 쾌적한 야외 러닝 코칭입니다.\\"}"
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("gemini-3.8-flash"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(unavailableError));

        server.expect(requestTo(EXPECTED_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value(TEST_FALLBACK_MODEL))
                .andRespond(withSuccess(fallbackAiResponse, MediaType.APPLICATION_JSON));

        CoachingService service = new CoachingService(
                airQualityService,
                userService,
                builder.build(),
                new ObjectMapper(),
                AI_BASE_URL,
                TEST_API_KEY,
                "gemini-3.8-flash",
                TEST_FALLBACK_MODEL
        );

        CoachingResponse response = service.diagnose(new CoachingRequest(null, "종로구", "러닝", "GENERAL"));

        server.verify();
        assertThat(response.recommendation()).isEqualTo("RECOMMENDED");
        assertThat(response.feedback()).isEqualTo("보조 모델에서 생성한 쾌적한 야외 러닝 코칭입니다.");
    }
}
