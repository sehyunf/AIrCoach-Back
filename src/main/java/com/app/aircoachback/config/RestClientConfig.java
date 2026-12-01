package com.app.aircoachback.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * 외부 API(에어코리아 공공데이터, 생성형 AI) 연동용 RestClient 빈 및 타임아웃 설정.
 */
@Configuration
public class RestClientConfig {

    @Bean(name = "airKoreaRestClient")
    public RestClient airKoreaRestClient(
            @Value("${external.airkorea.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${external.airkorea.read-timeout-ms:10000}") long readTimeoutMs
    ) {
        return buildRestClient(
                Duration.ofMillis(connectTimeoutMs),
                Duration.ofMillis(readTimeoutMs)
        );
    }

    @Bean(name = "aiRestClient")
    public RestClient aiRestClient(
            @Value("${external.ai.connect-timeout-ms:10000}") long connectTimeoutMs,
            @Value("${external.ai.read-timeout-ms:60000}") long readTimeoutMs
    ) {
        return buildRestClient(
                Duration.ofMillis(connectTimeoutMs),
                Duration.ofMillis(readTimeoutMs)
        );
    }

    private RestClient buildRestClient(
            Duration connectTimeout,
            Duration readTimeout
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }
}
