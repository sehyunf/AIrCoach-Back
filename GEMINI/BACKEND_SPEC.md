# AIrCoach Backend 명세서

> **프로젝트**: `AIrCoachBack` (`com.app.aircoachback`)  
> **목적**: Android 클라이언트(Java/XML, API 24+)와 외부 API(에어코리아 공공데이터, 생성형 AI) 간 중계 및 Oracle XE 데이터 영속화를 담당하는 Spring Boot 백엔드 서버  
> **기준 문서**: 실제 구현 코드(`src/main/java/com/app/aircoachback/**`, `build.gradle`, `application.yml`) 기준 작성

---

## 1. 기술 스택 및 실행 환경

| 항목 | 구성 |
|---|---|
| **Language** | Java 17 |
| **Framework** | Spring Boot `4.2.0` (Spring Web MVC, Spring Data JPA, Validation, AOP) |
| **Build Tool** | Gradle (`build.gradle`) |
| **Database** | Oracle XE (`localhost:1521/XE`, `ojdbc17`), Hibernate `ddl-auto: validate` |
| **API Docs** | Springdoc OpenAPI 3 (`3.2.1`) — Swagger UI: `/swagger-ui/index.html`, OpenAPI JSON: `/v3/api-docs` |
| **HTTP Client** | Spring `RestClient` (`SimpleClientHttpRequestFactory`, 용도별 타임아웃 분리) |
| **Utilities** | Lombok, Jackson 3 (`tools.jackson.databind.ObjectMapper`) |
| **Server Port** | `8080` (`http://localhost:8080`) |

---

## 2. 패키지 및 아키텍처 구조

```text
com.app.aircoachback
├── AIrCoachBackApplication.java        # Spring Boot 엔트리포인트
├── config
│   ├── GlobalExceptionHandler.java     # @RestControllerAdvice 전역 예외 처리 (표준 ErrorResponse)
│   ├── LoggingAspect.java              # Controller/Service 실행 시간·지연(>=1000ms)·예외 로깅 AOP
│   ├── OpenApiConfig.java              # Swagger / OpenAPI 3 메타데이터 설정
│   ├── RestClientConfig.java           # airKoreaRestClient / aiRestClient 빈 및 타임아웃 설정
│   └── WebConfig.java                  # /api/** CORS 정책 설정
├── controller
│   ├── ControllerResponseHelper.java   # 성공 응답(Map) 공통 포맷 헬퍼
│   ├── UserController.java             # /api/users
│   ├── FavoriteLocationController.java # /api/favorites
│   ├── ActivityLogController.java      # /api/activity-logs
│   ├── AirQualityController.java       # /api/air-quality
│   └── CoachingController.java         # /api/coaching
├── service
│   ├── UserService.java                # 회원 CRUD 및 민감군/알림 설정
│   ├── FavoriteLocationService.java    # 즐겨찾기 측정소 관리
│   ├── ActivityLogService.java         # 활동 이력 저장/조회 및 평점 관리
│   ├── AirQualityService.java          # 에어코리아 API 조회 및 안전 파싱
│   └── CoachingService.java            # AI 진단 호출 및 규칙 기반 폴백 판정
├── repository
│   ├── UserRepository.java
│   ├── FavoriteLocationRepository.java
│   └── ActivityLogRepository.java
├── entity
│   ├── BaseTimeEntity.java             # created_at (@PrePersist) 공통 매핑
│   ├── User.java                       # TB_USER / SEQ_TB_USER
│   ├── FavoriteLocation.java           # FAVORITE_LOCATION / SEQ_FAVORITE_LOCATION
│   └── ActivityLog.java                # ACTIVITY_LOG / SEQ_ACTIVITY_LOG
└── dto                                 # 요청/응답 Java Record DTO (엔티티 직접 노출 금지)
```

### 횡단 관심사 설정 요약
- **CORS (`WebConfig`)**: `/api/**` 경로에 `GET, POST, PUT, PATCH, DELETE, OPTIONS` 허용, `maxAge=3600`, 허용 오리진은 `app.cors.allowed-origin-patterns`(기본값 `*`).
- **로깅 (`LoggingAspect`)**: 컨트롤러(`[API]`), 서비스(`[SERVICE]`) 실행 시간 측정. 일반 API는 `1000ms` 이상, AI 코칭(`CoachingController`/`CoachingService`)은 `30000ms` 이상 소요 시 `WARN` 지연 로그 출력, 예외 발생 시 `ERROR` 로깅.
- **RestClient 타임아웃 (`RestClientConfig`)**:
  - `airKoreaRestClient`: `connect-timeout-ms` 기본 `5000ms`, `read-timeout-ms` 기본 `10000ms`
  - `aiRestClient`: `connect-timeout-ms` 기본 `10000ms`, `read-timeout-ms` 기본 `60000ms`

---

## 3. 공통 응답 및 에러 규격

### 3.1 성공 응답 형식 (`ControllerResponseHelper`)

- **단건 조회/생성/수정/삭제** (`200 OK` 또는 `201 Created`):
```json
{
  "message": "처리 결과 메시지",
  "<dataKey>": { "...": "..." }
}
```
- **목록 조회** (`200 OK`):
```json
{
  "message": "조회 성공 메시지",
  "<listKey>": [ { "...": "..." } ],
  "count": 1
}
```

### 3.2 에러 응답 형식 (`ErrorResponse`, `GlobalExceptionHandler`)

```json
{
  "timestamp": "2026-11-30T13:11:08.914",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "요청 값 검증에 실패했습니다.",
  "path": "/api/users",
  "fieldErrors": [
    {
      "field": "email",
      "message": "올바른 이메일 형식이 아닙니다."
    }
  ]
}
```

| 발생 예외 | HTTP Status | `code` | 설명 |
|---|---|---|---|
| `MethodArgumentNotValidException` / `HandlerMethodValidationException` / `ConstraintViolationException` | `400 Bad Request` | `VALIDATION_ERROR` | 요청 본문·파라미터 Bean Validation 실패 (`fieldErrors` 포함) |
| `MissingServletRequestParameterException` / `MethodArgumentTypeMismatchException` / `HttpMessageNotReadableException` | `400 Bad Request` | `BAD_REQUEST` | 필수 파라미터 누락, 타입 불일치, JSON 파싱 오류 |
| `IllegalArgumentException` | `400 Bad Request` | `INVALID_ARGUMENT` | 리소스 미존재, 이메일/즐겨찾기 중복, 잘못된 인자 등 비즈니스 오류 |
| `RestClientException` | `502 Bad Gateway` | `EXTERNAL_API_ERROR` | 외부 API 통신 오류 |
| `IllegalStateException` | `502 Bad Gateway` | `PROCESSING_ERROR` | 에어코리아 API 호출 실패·오류 응답·파싱 실패 등 처리 상태 오류 |
| `Exception` (기타) | `500 Internal Server Error` | `INTERNAL_SERVER_ERROR` | 예기치 못한 서버 내부 오류 |

---

## 4. 공통 코드 / 열거 값

| 항목 | 허용 값 | 설명 |
|---|---|---|
| **민감군 구분 (`sensitivityGroup`)** | `GENERAL`, `SENSITIVE`, `ATHLETE`, `CHILD_ELDERLY` | 일반인 / 민감군(호흡기·심혈관 질환 등) / 운동선수 / 어린이·노약자 |
| **AI 추천 판정 (`recommendation` / `aiRecommendation`)** | `RECOMMENDED`, `CAUTION`, `NOT_RECOMMENDED` | 야외 활동 추천 / 주의 / 비추천 |
| **알림 수신 여부 (`alertEnabled`)** | DTO: `Boolean` (`true`/`false`), DB: `CHAR(1)` (`Y`/`N`) | 회원 생성 시 미전달(`null`)이면 기본 `true`(`Y`) |

---

## 5. REST API 명세 (총 13개)

### 5.1 엔드포인트 요약

| 도메인 | Method | Endpoint | 요약 | 성공 상태 |
|---|---|---|---|---|
| **사용자** | `POST` | `/api/users` | 회원 등록 | `201 Created` |
| **사용자** | `GET` | `/api/users/{userId}` | 회원 조회 | `200 OK` |
| **사용자** | `PUT` | `/api/users/{userId}` | 회원 정보 수정 | `200 OK` |
| **사용자** | `DELETE` | `/api/users/{userId}` | 회원 삭제 | `200 OK` |
| **즐겨찾기 측정소** | `POST` | `/api/favorites` | 즐겨찾기 측정소 등록 | `201 Created` |
| **즐겨찾기 측정소** | `GET` | `/api/favorites/{userId}` | 즐겨찾기 측정소 목록 조회 | `200 OK` |
| **즐겨찾기 측정소** | `DELETE` | `/api/favorites/{locationId}?userId={userId}` | 즐겨찾기 측정소 삭제 | `200 OK` |
| **활동 로그** | `POST` | `/api/activity-logs` | 활동 로그 저장 | `201 Created` |
| **활동 로그** | `GET` | `/api/activity-logs/{userId}` | 사용자 활동 로그 목록 조회 | `200 OK` |
| **활동 로그** | `PATCH` | `/api/activity-logs/{logId}/rating?userId={userId}` | 활동 로그 평점 등록/수정 | `200 OK` |
| **대기질** | `GET` | `/api/air-quality/realtime?stationName={stationName}` | 측정소 실시간 대기질 조회 | `200 OK` |
| **대기질** | `GET` | `/api/air-quality/nearby?tmX={tmX}&tmY={tmY}` | 근접 측정소 목록 조회 | `200 OK` |
| **AI 코칭** | `POST` | `/api/coaching/diagnose` | AI 야외 활동 진단 | `200 OK` |

---

### 5.2 사용자 API (`/api/users`)

#### 1) 회원 등록 — `POST /api/users`
- **Request Body (`UserCreateRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `email` | `String` | Y | `@NotBlank`, `@Email`, 최대 100자, 중복 불가 |
| `nickname` | `String` | Y | `@NotBlank`, 최대 50자 |
| `sensitivityGroup` | `String` | Y | `GENERAL \| SENSITIVE \| ATHLETE \| CHILD_ELDERLY` |
| `alertEnabled` | `Boolean` | N | 미지정 시 `true`(`Y`) 기본 적용 |

- **Response (`201 Created`)**
```json
{
  "message": "에어코치 회원 등록 완료",
  "user": {
    "userId": 1,
    "email": "runner@example.com",
    "nickname": "에어러너",
    "sensitivityGroup": "ATHLETE",
    "alertEnabled": true,
    "createdAt": "2026-11-30T13:00:00"
  }
}
```
- **비즈니스 규칙**: 이미 존재하는 이메일이면 `400 INVALID_ARGUMENT` 반환.

#### 2) 회원 조회 — `GET /api/users/{userId}`
- **Path Variable**: `userId` (`Long`)
- **Response (`200 OK`)**: `message` (`"에어코치 회원 조회 성공"`), `user` (`UserResponse`)

#### 3) 회원 정보 수정 — `PUT /api/users/{userId}`
- **Path Variable**: `userId` (`Long`)
- **Request Body (`UserUpdateRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `nickname` | `String` | Y | `@NotBlank`, 최대 50자 |
| `sensitivityGroup` | `String` | Y | `GENERAL \| SENSITIVE \| ATHLETE \| CHILD_ELDERLY` |
| `alertEnabled` | `Boolean` | Y | `@NotNull` |

- **Response (`200 OK`)**: `message` (`"에어코치 회원 정보 수정 완료"`), `user` (`UserResponse`)

#### 4) 회원 삭제 — `DELETE /api/users/{userId}`
- **Path Variable**: `userId` (`Long`)
- **Response (`200 OK`)**
```json
{
  "message": "에어코치 회원 삭제 완료",
  "userId": 1
}
```

---

### 5.3 즐겨찾기 측정소 API (`/api/favorites`)

#### 1) 즐겨찾기 측정소 등록 — `POST /api/favorites`
- **Request Body (`FavoriteLocationCreateRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `userId` | `Long` | Y | `@NotNull` (존재하는 회원 ID) |
| `placeName` | `String` | Y | `@NotBlank`, 최대 100자 (예: `"우리집"`, `"회사"`) |
| `stationName` | `String` | Y | `@NotBlank`, 최대 100자 (예: `"종로구"`) |

- **Response (`201 Created`)**
```json
{
  "message": "즐겨찾기 측정소 등록이 완료되었습니다.",
  "favorite": {
    "locationId": 10,
    "userId": 1,
    "placeName": "회사",
    "stationName": "종로구",
    "createdAt": "2026-11-30T13:05:00"
  }
}
```
- **비즈니스 규칙**: 동일 사용자가 같은 `stationName`을 중복 등록하면 `400 INVALID_ARGUMENT` 반환.

#### 2) 즐겨찾기 측정소 목록 조회 — `GET /api/favorites/{userId}`
- **Path Variable**: `userId` (`Long`)
- **정렬**: `createdAt` 내림차순(최신순)
- **Response (`200 OK`)**
```json
{
  "message": "즐겨찾기 측정소 조회 성공",
  "favorites": [
    {
      "locationId": 10,
      "userId": 1,
      "placeName": "회사",
      "stationName": "종로구",
      "createdAt": "2026-11-30T13:05:00"
    }
  ],
  "count": 1
}
```

#### 3) 즐겨찾기 측정소 삭제 — `DELETE /api/favorites/{locationId}?userId={userId}`
- **Path Variable**: `locationId` (`Long`)
- **Query Param**: `userId` (`Long`, 필수 — 소유자 검증용)
- **Response (`200 OK`)**: `message` (`"즐겨찾기 측정소가 삭제되었습니다."`), `locationId`

---

### 5.4 활동 로그 API (`/api/activity-logs`)

#### 1) 활동 로그 저장 — `POST /api/activity-logs`
- **Request Body (`ActivityLogCreateRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `userId` | `Long` | Y | `@NotNull` (존재하는 회원 ID) |
| `activityType` | `String` | Y | `@NotBlank`, 최대 50자 (예: `"러닝"`, `"산책"`) |
| `airQualitySummary` | `String` | Y | `@NotBlank`, 최대 255자 |
| `aiRecommendation` | `String` | Y | `RECOMMENDED \| CAUTION \| NOT_RECOMMENDED` |
| `aiFeedback` | `String` | Y | `@NotBlank` (DB `CLOB` 저장) |
| `ratingScore` | `Double` | N | `0.0` ~ `5.0` 범위 |

- **Response (`201 Created`)**
```json
{
  "message": "야외 활동 로그 저장이 완료되었습니다.",
  "activityLog": {
    "logId": 100,
    "userId": 1,
    "activityType": "러닝",
    "airQualitySummary": "PM10 31㎍/㎥, PM2.5 10㎍/㎥, O3 0.007ppm, 통합지수 68(등급 2)",
    "aiRecommendation": "RECOMMENDED",
    "aiFeedback": "현재 대기질이 양호하여 야외 러닝을 진행하기 좋습니다.",
    "ratingScore": 4.5,
    "createdAt": "2026-11-30T13:10:00"
  }
}
```

#### 2) 사용자 활동 로그 조회 — `GET /api/activity-logs/{userId}`
- **Path Variable**: `userId` (`Long`)
- **정렬**: `createdAt` 내림차순(최신순)
- **Response (`200 OK`)**: `message` (`"야외 활동 로그 조회 성공"`), `activityLogs` (`List<ActivityLogResponse>`), `count`

#### 3) 활동 로그 평점 등록/수정 — `PATCH /api/activity-logs/{logId}/rating?userId={userId}`
- **Path Variable**: `logId` (`Long`)
- **Query Param**: `userId` (`Long`, 필수 — 소유자 검증용)
- **Request Body (`ActivityLogRatingRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `ratingScore` | `Double` | Y | `@NotNull`, `0.0` ~ `5.0` |

- **Response (`200 OK`)**: `message` (`"활동 로그 평점이 반영되었습니다."`), `activityLog` (`ActivityLogResponse`)

---

### 5.5 대기질 API (`/api/air-quality`)

#### 1) 측정소 실시간 대기질 조회 — `GET /api/air-quality/realtime`
- **Query Param**: `stationName` (`String`, `@NotBlank`, 예: `종로구`)
- **Response (`200 OK`)**
```json
{
  "message": "실시간 대기질 조회 성공",
  "airQuality": {
    "stationName": "종로구",
    "dataTime": "2026-11-30 13:00",
    "pm10Value": 31,
    "pm25Value": 10,
    "o3Value": 0.007,
    "khaiValue": 68,
    "khaiGrade": "2"
  }
}
```
- **파싱 규칙**: 에어코리아 응답 필드가 비어 있거나 `"-"`이거나 숫자 변환 불가 시 `null`로 안전 반환.

#### 2) 근접 측정소 목록 조회 — `GET /api/air-quality/nearby`
- **Query Param**: `tmX` (`double`, 필수), `tmY` (`double`, 필수) — TM 좌표계
- **Response (`200 OK`)**
```json
{
  "message": "근접 측정소 목록 조회 성공",
  "stations": [
    {
      "stationName": "중구",
      "addr": "서울 중구 덕수궁길 15 시청서소문별관 3동",
      "tmDistance": 0.5
    }
  ],
  "count": 1
}
```

---

### 5.6 AI 코칭 API (`/api/coaching`)

#### 1) AI 야외 활동 진단 — `POST /api/coaching/diagnose`
- **Request Body (`CoachingRequest`)**

| 필드 | 타입 | 필수 | 검증 규칙 |
|---|---|---|---|
| `userId` | `Long` | N | `sensitivityGroup` 미지정 시 DB에서 해당 사용자의 민감군 조회 |
| `stationName` | `String` | Y | `@NotBlank`, 최대 100자 |
| `activityType` | `String` | Y | `@NotBlank`, 최대 50자 (예: `"러닝"`, `"자전거"`) |
| `sensitivityGroup` | `String` | N | `GENERAL \| SENSITIVE \| ATHLETE \| CHILD_ELDERLY` |

- **민감군 결정 우선순위**:
  1. 요청의 `sensitivityGroup` 값이 있으면 해당 값 사용
  2. 없고 `userId`가 있으면 `TB_USER`에서 사용자의 `sensitivityGroup` 조회
  3. 둘 다 없으면 기본값 `GENERAL` 적용

- **Response (`200 OK`)**
```json
{
  "message": "AI 야외 활동 코칭 진단이 완료되었습니다.",
  "coaching": {
    "stationName": "종로구",
    "activityType": "러닝",
    "sensitivityGroup": "GENERAL",
    "recommendation": "RECOMMENDED",
    "feedback": "현재 종로구 대기질이 양호하여 러닝을 즐기기에 적합합니다. 충분한 수분 섭취와 준비운동 후 활동하세요.",
    "airQualitySummary": "PM10 31㎍/㎥, PM2.5 10㎍/㎥, O3 0.007ppm, 통합지수 68(등급 2)",
    "airQuality": {
      "stationName": "종로구",
      "dataTime": "2026-11-30 13:00",
      "pm10Value": 31,
      "pm25Value": 10,
      "o3Value": 0.007,
      "khaiValue": 68,
      "khaiGrade": "2"
    }
  }
}
```

- **AI 호출 실패 / 키 미설정 / JSON 파싱 실패 시 규칙 기반 폴백 판정 (`CoachingService.evaluateBaselineRecommendation`)**:

| 판정 | 일반군 (`GENERAL`) | 민감군 (`SENSITIVE`, `ATHLETE`, `CHILD_ELDERLY`) |
|---|---|---|
| **`NOT_RECOMMENDED`** | `PM10 > 150` 또는 `PM2.5 > 75` 또는 `O3 >= 0.15` | `PM10 > 80` 또는 `PM2.5 > 35` 또는 `O3 >= 0.09` |
| **`CAUTION`** | `PM10 > 80` 또는 `PM2.5 > 35` 또는 `O3 >= 0.09` | `PM10 > 50` 또는 `PM2.5 > 25` |
| **`RECOMMENDED`** | 그 외 | 그 외 |

---

## 6. 데이터베이스 스키마 (Oracle XE)

- **접속 URL**: `jdbc:oracle:thin:@localhost:1521/XE`
- **JPA DDL 전략**: `spring.jpa.hibernate.ddl-auto: validate` (기존 테이블·시퀀스 스키마 유지)
- **ID 생성 전략**: Oracle `SEQUENCE`, `@SequenceGenerator(allocationSize = 1)`
- **연관관계 로딩**: `@ManyToOne(fetch = FetchType.LAZY, optional = false)` (불필요한 `EAGER` 로딩 및 순환 참조 방지)

### 6.1 ERD

```mermaid
erDiagram
    TB_USER ||--o{ FAVORITE_LOCATION : "has"
    TB_USER ||--o{ ACTIVITY_LOG : "records"

    TB_USER {
        NUMBER user_id PK "SEQ_TB_USER"
        VARCHAR2 email UK "NOT NULL"
        VARCHAR2 nickname "NOT NULL"
        VARCHAR2 sensitivity_group "NOT NULL (GENERAL|SENSITIVE|ATHLETE|CHILD_ELDERLY)"
        CHAR alert_enabled "NOT NULL (Y|N, length=1)"
        TIMESTAMP created_at "NOT NULL"
    }

    FAVORITE_LOCATION {
        NUMBER location_id PK "SEQ_FAVORITE_LOCATION"
        NUMBER user_id FK "NOT NULL -> TB_USER.user_id"
        VARCHAR2 place_name "NOT NULL"
        VARCHAR2 station_name "NOT NULL"
        TIMESTAMP created_at "NOT NULL"
    }

    ACTIVITY_LOG {
        NUMBER log_id PK "SEQ_ACTIVITY_LOG"
        NUMBER user_id FK "NOT NULL -> TB_USER.user_id"
        VARCHAR2 activity_type "NOT NULL"
        VARCHAR2 air_quality_summary "NOT NULL"
        VARCHAR2 ai_recommendation "NOT NULL (RECOMMENDED|CAUTION|NOT_RECOMMENDED)"
        CLOB ai_feedback "NOT NULL"
        NUMBER rating_score "NULLABLE (0.0~5.0)"
        TIMESTAMP created_at "NOT NULL"
    }
```

### 6.2 시퀀스 매핑

| 테이블 | 엔티티 | 시퀀스명 | `allocationSize` |
|---|---|---|---|
| `TB_USER` | `User` | `SEQ_TB_USER` | `1` |
| `FAVORITE_LOCATION` | `FavoriteLocation` | `SEQ_FAVORITE_LOCATION` | `1` |
| `ACTIVITY_LOG` | `ActivityLog` | `SEQ_ACTIVITY_LOG` | `1` |

---

## 7. 외부 API 연동 명세

### 7.1 에어코리아 공공데이터 API (`AirQualityService`)

| 기능 | 엔드포인트 | 주요 파라미터 |
|---|---|---|
| 실시간 측정정보 조회 | `${external.airkorea.base-url}/getMsrstnAcctoRltmMesureDnsty` | `serviceKey`, `returnType=json`, `numOfRows=1`, `pageNo=1`, `stationName`, `dataTerm=DAILY`, `ver=1.3` |
| 근접 측정소 목록 조회 | `${external.airkorealoc.base-url}/getNearbyMsrstnList` | `serviceKey`, `returnType=json`, `tmX`, `tmY` |

- **프로토콜**: `http://apis.data.go.kr/B552584/...` 사용 (`https://` 포트 443의 간헐적 Connect/TLS 지연 및 타임아웃 회피).
- **인증키 인코딩 처리**:
  - Decoding 키와 Encoding 키 모두 입력 가능하도록 `UriUtils.decode`(값에 `%` 포함 시) 후 `URLEncoder.encode(..., UTF_8).replace("+", "%20")`로 **명시적 단일 인코딩**을 수행하고 `UriComponentsBuilder...build(true)`로 조립.
  - 이를 통해 이중 인코딩(`%252B`) 및 `UriComponentsBuilder.encode()`의 `+`/`/` 미인코딩으로 인한 `403 SERVICE_KEY_IS_NOT_REGISTERED_ERROR`를 동시에 방지.
- **응답 검증**: `response.header.resultCode`가 `"00"`이 아니면 예외 처리(`502 PROCESSING_ERROR`).

### 7.2 생성형 AI API (`CoachingService`)

- **엔드포인트**: `${external.ai.base-url}/chat/completions` (기본값 `https://generativelanguage.googleapis.com/v1beta/openai/`)
- **모델**: `${external.ai.model}` (기본값 `gemini-3.1-flash-lite`), 1차 실패 시 보조 모델 `${external.ai.fallback-model}` (기본값 `gemini-flash-lite-latest`) 자동 재시도, `temperature: 0.3`
- **인증 헤더**: `Authorization: Bearer ${external.ai.api-key}`
- **응답 처리**: 마크다운 코드펜스(```` ```json ````) 자동 제거 후 `recommendation`·`feedback` JSON 파싱. 유효하지 않은 값이거나 통신 오류 발생 시 규칙 기반 폴백 응답 반환(서비스 중단 방지).

---

## 8. 환경변수 및 빌드·검증 가이드

### 8.1 주요 환경변수 / 설정 프로퍼티

> 보안상 DB 비밀번호, 에어코리아 인증키, AI API 키는 코드/Git에 커밋하지 않고 환경변수로 주입합니다.

| 환경변수 / 프로퍼티 | 용도 | 기본값 |
|---|---|---|
| `DB_USERNAME` | Oracle XE 계정명 | `hr` |
| `DB_PASSWORD` | Oracle XE 비밀번호 | (환경변수 주입 권장) |
| `AIRKOREA_API_KEY` | 에어코리아 공공데이터 인증키 (Decoding/Encoding 모두 호환) | (환경변수 주입 권장) |
| `AI_API_URL` | 생성형 AI OpenAI 호환 Base URL | `https://generativelanguage.googleapis.com/v1beta/openai/` |
| `AI_API_KEY` | 생성형 AI API 키 | (환경변수 주입 권장) |
| `AI_MODEL` | 생성형 AI 기본 모델명 | `gemini-3.1-flash-lite` |
| `AI_FALLBACK_MODEL` | 1차 모델 실패 시 재시도할 보조 모델명 | `gemini-flash-lite-latest` |
| `external.airkorea.connect-timeout-ms` | 에어코리아 연결 타임아웃 | `5000` |
| `external.airkorea.read-timeout-ms` | 에어코리아 응답 타임아웃 | `10000` |
| `external.ai.connect-timeout-ms` | AI API 연결 타임아웃 (`AI_CONNECT_TIMEOUT_MS`) | `10000` |
| `external.ai.read-timeout-ms` | AI API 응답 타임아웃 (`AI_READ_TIMEOUT_MS`) | `60000` |
| `app.logging.slow-threshold-ms` | 일반 API 지연 경고 기준(ms) | `1000` |
| `app.logging.ai-slow-threshold-ms` | AI 코칭 지연 경고 기준(ms) | `30000` |
| `app.cors.allowed-origin-patterns` | CORS 허용 오리진 패턴 | `*` |

### 8.2 빌드·실행·테스트 명령어

```powershell
# 전체 테스트 실행 (Oracle XE 실행 필요)
.\gradlew.bat test

# 에어코리아 서비스 단위 테스트만 실행 (DB 없이 실행 가능)
.\gradlew.bat test --tests com.app.aircoachback.service.AirQualityServiceTest

# 로컬 서버 실행
.\gradlew.bat bootRun
```
