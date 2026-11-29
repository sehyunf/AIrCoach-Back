package com.app.aircoachback.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 컨트롤러 응답 Map 구성을 공통화하는 헬퍼 클래스.
 */
final class ControllerResponseHelper {

    private ControllerResponseHelper() {
    }

    static ResponseEntity<Map<String, Object>> ok(String message, String key, Object payload) {
        return createResponse(HttpStatus.OK, message, key, payload, null);
    }

    static ResponseEntity<Map<String, Object>> okList(String message, String key, List<?> items) {
        return createResponse(HttpStatus.OK, message, key, items, items.size());
    }

    static ResponseEntity<Map<String, Object>> created(String message, String key, Object payload) {
        return createResponse(HttpStatus.CREATED, message, key, payload, null);
    }

    private static ResponseEntity<Map<String, Object>> createResponse(
            HttpStatus status,
            String message,
            String key,
            Object payload,
            Integer count
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        body.put(key, payload);
        if (count != null) {
            body.put("count", count);
        }
        return ResponseEntity.status(status).body(body);
    }
}
