# teller — Ledger 대시보드

mint(조폐국)가 만든 캐러셀을 접수·전시·기록하는 **은행 창구(teller)**.
윈도우 랩탑에서 상시 구동하며, 스케줄·소재 큐·정본 DB를 가진 시스템의 두뇌다.

- **스택**: Spring Boot 4.1 · Java 17 · Thymeleaf · PostgreSQL(+Flyway) · Gradle
- **저장 설계**: 이미지 = 파일시스템(게시물별 폴더 자동 생성), DB = 메타데이터·지표만

## 기능

| 화면/API | 설명 |
|---|---|
| `POST /api/ingest` | mint 콜백 수신 — base64 이미지를 파일로 저장, Post upsert(job_id 멱등), 소재 큐 상태 연동. Bearer 토큰 검증 |
| `/posts` | 인스타 프로필 스타일 게시판 — 아바타·핸들·합계 + 썸네일 그리드(호버 시 지표) |
| `/posts/{id}` | 게시물 상세 — 이미지 캐러셀(스와이프·키보드·버튼), 캡션·해시태그(원클릭 복사), **지표 수동 입력**(좋아요·저장·댓글·도달), 발행 처리, 검수 기록 |
| `/topics` | 소재 큐 — 남은 주제 / 완료된 주제, 등록·상태 변경·삭제 |
| `/stats` | 통계 — 합계 카드·저장률(핵심 KPI)·시리즈별 집계·게시물별 추이 차트 |
| `/media/{postId}/{file}` | 슬라이드 이미지 서빙 (파일시스템 직접, 경로 조작 방지) |

전체 흐름: 대시보드 스케줄 → mint `POST /generate` 호출(주제 동봉) → mint가 생성 완료 후
`POST /api/ingest` 콜백 → 여기 게시판에 표시 → 사람이 검수·발행 → 지표 입력 → 통계.

## 환경변수

| 변수 | 기본값 | 설명 |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/postgres` | 기존 Postgres 인스턴스 주소 |
| `DB_USER` / `DB_PASSWORD` | `postgres` / `postgres` | DB 계정 |
| `DB_SCHEMA` | `teller` | 전용 스키마 — Flyway가 없으면 자동 생성 |
| `TELLER_MEDIA` | `~/ledger-media` | 이미지 저장 루트 |
| `TELLER_INGEST_TOKEN` | (없음) | mint 콜백 검증 토큰 — **배포 시 필수** (mint의 `MINT_CALLBACK_TOKEN`과 동일 값) |
| `TELLER_USER` / `TELLER_PASSWORD` | `admin` / `changeme` | 대시보드 로그인 계정 — **배포 시 변경 필수** |
| `TELLER_SECURITY` | `true` | `false`면 로그인 없이 접근 (로컬 개발 전용) |
| `TELLER_HANDLE` | `@money.class.kr` | 프로필 헤더에 표시할 핸들 |
| `PORT` | `8081` | 서버 포트 |

## 로컬 실행 (IntelliJ / gradle)

로컬 접속정보는 **`application-local.yml`**(레포 루트, gitignore)에 둔다.
`local` 프로필이 기본 활성이라, IntelliJ에서 `TellerApplication`을 그냥 Run 하거나
`./gradlew bootRun`만 실행하면 이 파일을 자동으로 읽는다 — 환경변수·별도 설정 불필요.

```yaml
# application-local.yml (레포 루트에 직접 생성 — 커밋 안 됨)
spring:
  datasource:
    url: jdbc:postgresql://<DB호스트>:<포트>/<DB명>
    username: <계정>
    password: <비밀번호>
teller:
  ingest-token: devtoken
  security:
    password: test1234
```

→ http://localhost:8081 (admin / 위 `teller.security.password`)

> 이 파일이 없으면 DB 접속값이 비어 기동에 실패한다(의도적 fail-fast — localhost로 조용히 붙지 않음).

콜백 수동 테스트:

```bash
curl -X POST localhost:8081/api/ingest -H 'Content-Type: application/json' -d '{
  "job_id":"manual-test","topic":"테스트","status":"generated","slide_count":0,
  "caption":"캡션","hashtags":["#태그"],"images":[]}'
```

## 윈도우 랩탑 배포

1. JDK 17+ 확인, 기존 PostgreSQL에 스키마는 자동 생성되므로 계정만 준비
2. 빌드: `gradlew.bat bootJar` → `build/libs/teller-0.0.1-SNAPSHOT.jar`
3. 실행 (환경변수는 시스템 환경변수 또는 실행 스크립트로):
   ```bat
   set SPRING_PROFILES_ACTIVE=prod
   set DB_URL=jdbc:postgresql://localhost:5432/기존DB명
   set DB_USER=... & set DB_PASSWORD=...
   set TELLER_PASSWORD=강한비밀번호
   set TELLER_INGEST_TOKEN=긴랜덤문자열
   set TELLER_MEDIA=C:\ledger\media
   java -jar teller-0.0.1-SNAPSHOT.jar
   ```
   (환경변수가 application-local.yml보다 우선. 랩탑엔 그 파일이 없으므로 위 값만으로 구동)
4. 리버스 프록시(Caddy)에서 `/ledger` 또는 서브도메인 → `localhost:8081` 연결
5. mint(Cloud Run) 배포 시 `MINT_CALLBACK_TOKEN`을 `TELLER_INGEST_TOKEN`과 같은 값으로,
   호출 페이로드의 `callback_url`을 `https://{DDNS}/api/ingest`로

## 다음 단계 (미구현)

- 스케줄러: `@Scheduled`로 큐에서 pending 꺼내 mint `POST /generate` 호출 (주제 상태 GENERATING 전이)
- 소재 발굴 버튼: mint에 `POST /suggest-topics` 추가 후 연동 (후보 받아 사람이 승인 → 큐 등록)
