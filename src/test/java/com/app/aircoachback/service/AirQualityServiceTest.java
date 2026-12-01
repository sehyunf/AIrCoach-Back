package com.app.aircoachback.service;

import com.app.aircoachback.dto.AirQualityResponse;
import com.app.aircoachback.dto.NearbyStationResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AirQualityServiceTest {

    private static final String AIR_QUALITY_BASE_URL = "http://apis.data.go.kr/B552584/ArpltnInforInqireSvc";
    private static final String STATION_LOC_BASE_URL = "http://apis.data.go.kr/B552584/MsrstnInfoInqireSvc";

    @Test
    void getRealtimeAirQuality_encodesDecodedKeyAndKoreanStationNameOnce() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String decodedKey = "abc+def/ghi==";
        String expectedUrl = AIR_QUALITY_BASE_URL
                + "/getMsrstnAcctoRltmMesureDnsty"
                + "?serviceKey=abc%2Bdef%2Fghi%3D%3D"
                + "&returnType=json&numOfRows=1&pageNo=1"
                + "&stationName=%EC%A2%85%EB%A1%9C%EA%B5%AC"
                + "&dataTerm=DAILY&ver=1.3";

        String sampleResponse = """
                {
                  "response": {
                    "header": { "resultCode": "00", "resultMsg": "NORMAL_CODE" },
                    "body": {
                      "items": [
                        {
                          "dataTime": "2026-11-30 13:00",
                          "pm10Value": "31",
                          "pm25Value": "10",
                          "o3Value": "0.007",
                          "khaiValue": "68",
                          "khaiGrade": "2"
                        }
                      ]
                    }
                  }
                }
                """;

        server.expect(requestTo(expectedUrl))
                .andRespond(withSuccess(sampleResponse, MediaType.APPLICATION_JSON));

        AirQualityService service = new AirQualityService(
                builder.build(),
                new ObjectMapper(),
                AIR_QUALITY_BASE_URL,
                decodedKey,
                STATION_LOC_BASE_URL,
                decodedKey
        );

        AirQualityResponse result = service.getRealtimeAirQuality("종로구");

        server.verify();
        assertThat(result.stationName()).isEqualTo("종로구");
        assertThat(result.dataTime()).isEqualTo("2026-11-30 13:00");
        assertThat(result.pm10Value()).isEqualTo(31);
        assertThat(result.pm25Value()).isEqualTo(10);
        assertThat(result.o3Value()).isEqualTo(0.007);
        assertThat(result.khaiValue()).isEqualTo(68);
        assertThat(result.khaiGrade()).isEqualTo("2");
    }

    @Test
    void getNearbyStations_doesNotDoubleEncodeAlreadyEncodedKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String encodedKey = "abc%2Bdef%2Fghi%3D%3D";
        String expectedUrl = STATION_LOC_BASE_URL
                + "/getNearbyMsrstnList"
                + "?serviceKey=abc%2Bdef%2Fghi%3D%3D"
                + "&returnType=json&tmX=198000.0&tmY=452000.0";

        String sampleResponse = """
                {
                  "response": {
                    "header": { "resultCode": "00", "resultMsg": "NORMAL_CODE" },
                    "body": {
                      "items": [
                        {
                          "stationName": "중구",
                          "addr": "서울 중구 덕수궁길 15",
                          "tm": 0.5
                        }
                      ]
                    }
                  }
                }
                """;

        server.expect(requestTo(expectedUrl))
                .andRespond(withSuccess(sampleResponse, MediaType.APPLICATION_JSON));

        AirQualityService service = new AirQualityService(
                builder.build(),
                new ObjectMapper(),
                AIR_QUALITY_BASE_URL,
                encodedKey,
                STATION_LOC_BASE_URL,
                encodedKey
        );

        List<NearbyStationResponse> stations = service.getNearbyStations(198000.0, 452000.0);

        server.verify();
        assertThat(stations).hasSize(1);
        assertThat(stations.get(0).stationName()).isEqualTo("중구");
        assertThat(stations.get(0).tmDistance()).isEqualTo(0.5);
    }
}
