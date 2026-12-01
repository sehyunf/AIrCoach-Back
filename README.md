<div align="center">

# 🌬️ AIrCoach Backend

**실시간 대기질 데이터와 생성형 AI를 결합한 맞춤형 야외 활동 코칭 백엔드 서버**

[![Java](https://img.shields.io/badge/Java-17-007396?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Oracle XE](https://img.shields.io/badge/Oracle%20XE-Database-F80000?style=for-the-badge&logo=oracle&logoColor=white)](https://www.oracle.com/database/technologies/appdev/xe.html)
[![Gradle](https://img.shields.io/badge/Gradle-Build-02303A?style=for-the-badge&logo=gradle&logoColor=white)](https://gradle.org/)
[![Swagger](https://img.shields.io/badge/OpenAPI%203-Swagger%20UI-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](https://springdoc.org/)

<p>
  <a href="#-프로젝트-소개">프로젝트 소개</a> •
  <a href="#-주요-기능">주요 기능</a> •
  <a href="#-시스템-아키텍처">아키텍처</a> •
  <a href="#-기술-스택">기술 스택</a> •
  <a href="#-데이터베이스-설계">ERD</a> •
  <a href="#-api-명세">API 명세</a> •
  <a href="#-시작하기">시작하기</a>
</p>

</div>

---

## 📖 프로젝트 소개

**AIrCoach(에어코치)** 는 사용자의 건강 민감군과 현재 위치의 실시간 대기질을 분석해 야외 활동 적합 여부와 행동 지침을 코칭해 주는 서비스입니다.

이 저장소는 Android 클라이언트(Java/XML, API 24+)와 외부 API(**에어코리아 공공데이터**, **Google Gemini 생성형 AI**) 사이의 안전한 중계(Proxy)와 **Oracle XE** 기반 데이터 영속화를 담당하는 Spring Boot REST API 백엔드입니다.

---

## ✨ 주요 기능

| 영역 | 기능 설명 |
| :--- | :--- |
| **🌫️ 실시간 대기질 조회** | 에어코리아 공공데이터 API(`getMsrstnAcctoRltmMesureDnsty`, `getNearbyMsrstnList`)를 연동해 측정소별 `PM10`, `PM2.5`, `O3`, 통합대기환경지수(`KHAI`) 및 TM 좌표 기반 근접 측정소 목록을 제공합니다. 인증키 단일 인코딩 정규화와 결측치(`-`) 안전 파싱을 지원합니다. |
| **🤖 AI 맞춤형 야외 활동 코칭** | 실시간 대기질 수치, 활동 유형, 사용자 민감군(`GENERAL`, `SENSITIVE`, `ATHLETE`, `CHILD_ELDERLY`)을 조합한 프롬프트로 `RECOMMENDED` / `CAUTION` / `NOT_RECOMMENDED` 판정과 한국어 코칭 피드백을 생성합니다. 기본 모델 실패 시 **Fallback 모델 자동 전환**, AI 장애 시 **규칙 기반(Baseline) 폴백 진단**으로 무중단 응답을 보장합니다. |
| **👤 사용자 & 민감군 프로필** | 회원 등록·조회·수정·삭제 및 민감군 구분·알림 수신(`Y`/`N`) 설정을 관리합니다. |
| **⭐ 즐겨찾기 측정소** | 자주 확인하는 장소명과 측정소명을 사용자별로 등록·조회·삭제합니다. |
| **📝 활동 로그 & 평점 관리** | AI 코칭 진단 이력을 저장하고 최신순으로 조회하며, `0.0 ~ 5.0` 범위의 사용자 평점을 등록/수정합니다. |
| **🛡️ 운영 안정성 & 문서화** | `@RestControllerAdvice` 기반 표준 `ErrorResponse`, AOP 기반 계층별 실행 시간 및 지연 호출 감지 로깅, SpringDoc OpenAPI 3(Swagger UI) 자동 문서를 제공합니다. |

---

## 🏗️ 시스템 아키텍처

```mermaid
flowchart LR
    Client["📱 Android Client\n(Java/XML, API 24+)"]

    subgraph Backend["⚙️ AIrCoach Backend (Spring Boot 4.2.0)"]
        direction TB
        Filter["WebConfig (CORS)\nLoggingAspect (AOP)\nGlobalExceptionHandler"]
        Controller["Controller Layer\n(REST API + Validation)"]
        Service["Service Layer\n(AirQuality / Coaching / User / Favorite / Log)"]
        Repo["Repository Layer\n(Spring Data JPA)"]
        Controller --> Service --> Repo
    end

    subgraph External["🌐 External APIs"]
        AirKorea["에어코리아 공공데이터\n실시간 측정정보 · 근접 측정소"]
        Gemini["Google Gemini API\n(OpenAI Compatible Endpoint)"]
    end

    DB[("🗄️ Oracle XE\nTB_USER\nFAVORITE_LOCATION\nACTIVITY_LOG")]

    Client <-->|REST / JSON| Controller
    Service <-->|"airKoreaRestClient\n(5s / 10s timeout)"| AirKorea
    Service <-->|"aiRestClient\n(10s / 60s timeout)"| Gemini
    Repo <-->|JDBC / Hibernate| DB
```

### AI 코칭 다중 폴백(Resilience) 흐름

```mermaid
flowchart LR
    Req["진단 요청"] --> AQ["에어코리아 실시간 대기질 조회"]
    AQ --> Primary["1차: Primary AI 모델 호출"]
    Primary -->|성공 & JSON 검증| Res["코칭 응답 반환"]
    Primary -->|실패/타임아웃| Fallback["2차: Fallback AI 모델 호출"]
    Fallback -->|성공 & JSON 검증| Res
    Fallback -->|실패 또는 API 키 미설정| Rule["3차: 민감군·농도 기준 규칙 기반 진단"]
    Rule --> Res
```

---

## 🛠️ 기술 스택

| 구분 | 기술 | 상세 |
| :--- | :--- | :--- |
| **Language** | Java 17 | Gradle Toolchain (`JavaLanguageVersion.of(17)`) |
| **Framework** | Spring Boot 4.2.0 | WebMVC, Data JPA, Validation, AspectJ, RestClient |
| **Database** | Oracle XE | `ojdbc17`, Sequence 기반 PK 생성 (`allocationSize = 1`), `ddl-auto: validate` |
| **External API** | AirKorea Open API | 실시간 측정정보 조회(`ver 1.3`), TM 좌표 근접 측정소 조회 |
| **Generative AI** | Google Gemini API | OpenAI 호환 Chat Completions 엔드포인트 |
| **API Docs** | SpringDoc OpenAPI 3 | `springdoc-openapi-starter-webmvc-ui:3.2.1` |
| **Build & Test** | Gradle, JUnit 5 | Lombok, Spring Boot Test (`data-jpa-test`, `webmvc-test`) |

---

## 📂 프로젝트 구조

```text
AIrCoachBack
├── build.gradle
├── settings.gradle
└── src
    ├── main
    │   ├── java/com/app/aircoachback
    │   │   ├── AIrCoachBackApplication.java
    │   │   ├── config/          # RestClient 타임아웃, CORS, OpenAPI, AOP 로깅, 전역 예외 처리
    │   │   ├── controller/      # 도메인별 REST 컨트롤러 및 공통 응답 헬퍼
    │   │   ├── dto/             # Java Record 기반 요청/응답/에러 DTO
    │   │   ├── entity/          # Oracle XE 테이블·시퀀스 매핑 JPA 엔티티
    │   │   ├── repository/      # Spring Data JPA 레포지토리
    │   │   └── service/         # 대기질 파싱, AI 코칭 진단, 회원·즐겨찾기·로그 비즈니스 로직
    │   └── resources
    │       └── application.yml  # DB, JPA, 외부 API 환경변수 설정
    └── test
        └── java/com/app/aircoachback
            ├── AIrCoachBackApplicationTests.java
            └── service/
                ├── AirQualityServiceTest.java
                └── CoachingServiceTest.java
```

---

## 🗄️ 데이터베이스 설계

Oracle XE(`localhost:1521/XE`)를 사용하며, 기존 DDL 및 시퀀스 무결성을 유지하기 위해 `spring.jpa.hibernate.ddl-auto: validate` 정책을 적용합니다. Oracle 예약어 `USER`와의 충돌을 피하기 위해 사용자 테이블은 `TB_USER`로 명명했습니다.

```mermaid
erDiagram
    TB_USER ||--o{ FAVORITE_LOCATION : "has"
    TB_USER ||--o{ ACTIVITY_LOG : "records"

    TB_USER {
        NUMBER user_id PK "SEQ_TB_USER"
        VARCHAR2 email UK "이메일 (UNIQUE, NOT NULL)"
        VARCHAR2 nickname "닉네임"
        VARCHAR2 sensitivity_group "GENERAL | SENSITIVE | ATHLETE | CHILD_ELDERLY"
        CHAR alert_enabled "Y | N"
        TIMESTAMP created_at "생성 일시"
    }

    FAVORITE_LOCATION {
        NUMBER location_id PK "SEQ_FAVORITE_LOCATION"
        NUMBER user_id FK "TB_USER.user_id"
        VARCHAR2 place_name "사용자 지정 장소명"
        VARCHAR2 station_name "에어코리아 측정소명"
        TIMESTAMP created_at "생성 일시"
    }

    ACTIVITY_LOG {
        NUMBER log_id PK "SEQ_ACTIVITY_LOG"
        NUMBER user_id FK "TB_USER.user_id"
        VARCHAR2 activity_type "야외 활동 유형"
        VARCHAR2 air_quality_summary "대기질 수치 요약"
        VARCHAR2 ai_recommendation "RECOMMENDED | CAUTION | NOT_RECOMMENDED"
        CLOB ai_feedback "AI 코칭 피드백 본문"
        NUMBER rating_score "평점 (0.0 ~ 5.0)"
        TIMESTAMP created_at "생성 일시"
    }
```

- **시퀀스 전략**: `SEQ_TB_USER`, `SEQ_FAVORITE_LOCATION`, `SEQ_ACTIVITY_LOG` 모두 `@SequenceGenerator(allocationSize = 1)`로 설정되어 있습니다.
- **연관관계 전략**: 모든 `@ManyToOne` 연관관계에 `FetchType.LAZY`를 적용해 불필요한 조회 및 순환 참조를 방지합니다.

---

## 📡 API 명세

서버 실행 후 아래 경로에서 인터랙티브 OpenAPI 문서를 확인할 수 있습니다.

- **Swagger UI**: `http://localhost:8080/swagger-ui/index.html`
- **OpenAPI Spec (JSON)**: `http://localhost:8080/v3/api-docs`

### 엔드포인트 요약

| 도메인 | Method | Endpoint | 설명 |
| :--- | :---: | :--- | :--- |
| **대기질** | `GET` | `/api/air-quality/realtime?stationName={측정소명}` | 측정소별 실시간 대기질 조회 (`PM10`, `PM2.5`, `O3`, `KHAI`) |
| **대기질** | `GET` | `/api/air-quality/nearby?tmX={x}&tmY={y}` | TM 좌표 기준 근접 측정소 목록 조회 |
| **AI 코칭** | `POST` | `/api/coaching/diagnose` | 실시간 대기질·민감군 기반 AI 야외 활동 진단 |
| **사용자** | `POST` | `/api/users` | 신규 회원 등록 |
| **사용자** | `GET` | `/api/users/{userId}` | 회원 프로필 조회 |
| **사용자** | `PUT` | `/api/users/{userId}` | 닉네임, 민감군, 알림 설정 수정 |
| **사용자** | `DELETE` | `/api/users/{userId}` | 회원 계정 삭제 |
| **즐겨찾기** | `POST` | `/api/favorites` | 즐겨찾기 측정소 등록 |
| **즐겨찾기** | `GET` | `/api/favorites/{userId}` | 사용자 즐겨찾기 측정소 목록 조회 |
| **즐겨찾기** | `DELETE` | `/api/favorites/{locationId}?userId={userId}` | 즐겨찾기 측정소 삭제 |
| **활동 로그** | `POST` | `/api/activity-logs` | 야외 활동 및 AI 코칭 이력 저장 |
| **활동 로그** | `GET` | `/api/activity-logs/{userId}` | 사용자 활동 로그 최신순 목록 조회 |
| **활동 로그** | `PATCH` | `/api/activity-logs/{logId}/rating?userId={userId}` | 활동 로그 평점(`0.0 ~ 5.0`) 등록/수정 |

<details>
<summary>📌 주요 요청 / 응답 JSON 예시 보기</summary>

#### 1. AI 야외 활동 진단 요청 (`POST /api/coaching/diagnose`)

```json
{
  "userId": 1,
  "stationName": "종로구",
  "activityType": "러닝",
  "sensitivityGroup": "ATHLETE"
}
```

#### 2. AI 야외 활동 진단 응답 (`200 OK`)

```json
{
  "message": "AI 야외 활동 코칭 진단이 완료되었습니다.",
  "coaching": {
    "stationName": "종로구",
    "activityType": "러닝",
    "sensitivityGroup": "ATHLETE",
    "recommendation": "RECOMMENDED",
    "feedback": "현재 종로구의 미세먼지와 초미세먼지 수치가 양호하여 야외 러닝을 진행하기 적합합니다. 호흡량이 많은 운동이므로 충분한 수분 섭취와 준비 운동을 병행해 주세요.",
    "airQualitySummary": "PM10 24㎍/㎥, PM2.5 12㎍/㎥, O3 0.031ppm, 통합지수 48(등급 1)",
    "airQuality": {
      "stationName": "종로구",
      "dataTime": "2026-12-01 16:00",
      "pm10Value": 24,
      "pm25Value": 12,
      "o3Value": 0.031,
      "khaiValue": 48,
      "khaiGrade": "1"
    }
  }
}
```

#### 3. 표준 에러 응답 (`ErrorResponse`)

```json
{
  "timestamp": "2026-12-01T16:30:00",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "요청 값 검증에 실패했습니다.",
  "path": "/api/coaching/diagnose",
  "fieldErrors": [
    {
      "field": "stationName",
      "message": "측정소명은 필수입니다."
    }
  ]
}
```

</details>

---

## 🚀 시작하기

### 사전 요구사항

- **JDK 17** 이상
- **Oracle Database XE** (`localhost:1521/XE`, `TB_USER` / `FAVORITE_LOCATION` / `ACTIVITY_LOG` 테이블 및 시퀀스 사전 생성)
- **에어코리아 공공데이터포털 API 인증키** (Decoding 키 권장)
- **Google Gemini API 키**

### 환경변수 설정

보안을 위해 DB 계정과 외부 API 키는 환경변수로 주입합니다.

| 환경변수 | 필수 여부 | 설명 | 기본값 / 예시 |
| :--- | :---: | :--- | :--- |
| `DB_USERNAME` | 권장 | Oracle XE 접속 계정명 | `hr` |
| `DB_PASSWORD` | 권장 | Oracle XE 접속 비밀번호 | (환경변수 주입 권장) |
| `AIRKOREA_API_KEY` | 필수 | 공공데이터포털 에어코리아 인증키 | Decoding 키 사용 권장 |
| `AI_API_KEY` | 필수 | 생성형 AI API 인증키 | (미설정 시 규칙 기반 폴백 동작) |
| `AI_API_URL` | 선택 | OpenAI 호환 AI 엔드포인트 URL | `https://generativelanguage.googleapis.com/v1beta/openai/` |
| `AI_MODEL` | 선택 | 1차 호출 AI 모델명 | `gemini-3.1-flash-lite` |
| `AI_FALLBACK_MODEL` | 선택 | 1차 실패 시 전환할 백업 모델명 | `gemini-flash-lite-latest` |
| `AI_CONNECT_TIMEOUT_MS` | 선택 | AI API 연결 타임아웃 (ms) | `10000` |
| `AI_READ_TIMEOUT_MS` | 선택 | AI API 응답 대기 타임아웃 (ms) | `60000` |

### 실행 방법

#### Windows (PowerShell)

```powershell
$env:DB_USERNAME="your_db_user"
$env:DB_PASSWORD="your_db_password"
$env:AIRKOREA_API_KEY="your_airkorea_decoding_key"
$env:AI_API_KEY="your_gemini_api_key"

.\gradlew.bat bootRun
```

#### macOS / Linux

```bash
export DB_USERNAME="your_db_user"
export DB_PASSWORD="your_db_password"
export AIRKOREA_API_KEY="your_airkorea_decoding_key"
export AI_API_KEY="your_gemini_api_key"

./gradlew bootRun
```

서버가 정상 기동되면 `http://localhost:8080`에서 요청을 수신합니다.

---

## 🧪 테스트 및 빌드

```bash
# 단위 테스트 실행 (macOS / Linux)
./gradlew test

# 단위 테스트 실행 (Windows)
.\gradlew.bat test

# 전체 빌드
./gradlew build
```

### 주요 테스트 항목

- `AirQualityServiceTest` — 에어코리아 응답 파싱, 결측치(`-`) 안전 처리, 인증키 인코딩 정규화 검증
- `CoachingServiceTest` — AI 응답 파싱, 모델 폴백 및 API 오류 시 규칙 기반 진단 폴백 검증
- `AIrCoachBackApplicationTests` — Spring 애플리케이션 컨텍스트 기동 검증

---

<div align="center">
  <sub>Built with Spring Boot &amp; Oracle XE for <strong>AIrCoach</strong></sub>
</div>
