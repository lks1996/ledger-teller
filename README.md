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
| `/posts/{id}` | 게시물 상세 — 이미지 캐러셀, 캡션·해시태그(원클릭 복사), **지표 스냅샷 기록**(측정 시점별로 누적), 외부 사실 기준일·팩트 브리프, 발행 처리 |
| `/topics` | 소재 큐 — 남은 주제 / 완료된 주제, 등록·상태 변경·삭제 |
| `/stats` | 통계 — 합계·시리즈별 집계·**측정일별 추이**·**발행 후 24시간 저장률**(알고리즘 핵심 구간) |
| `/media/{postId}/{file}` | 슬라이드 이미지 서빙 (파일시스템 직접, 경로 조작 방지) |

## 생성 흐름 (teller가 오케스트레이터)

```
스케줄(매일 09:00) 또는 '지금 생성' 버튼
  → 소재 큐에서 PENDING 1건 → GENERATING 전이(발송 시각 기록)
  → mint POST /generate 동기 호출 ─────────── 생성이 끝날 때까지 대기
  → 응답 본문으로 결과 수신(이미지 base64 포함) → 로컬 디스크 저장 + DB 기록
  → 소재 GENERATED 전이, 슬랙 알림
      ✗ 실패·타임아웃(기본 20분) → 소재를 PENDING으로 되돌림 + 슬랙 알림 → 다음 회차 재시도
      ✗ teller 재시작으로 호출을 잃어도 → 회수 잡(5분 주기)이 GENERATING 방치분을 PENDING 복구
```

**왜 동기 호출인가**: 결과가 응답 하나로 오므로 콜백이 필요 없다 —
랩탑이 외부에 열려 있어야 할 이유도, 콜백 유실로 산출물이 증발할 경로도 사라진다.
Cloud Run도 '작업 중'임을 알아 인스턴스를 죽이지 않는다.
(`POST /api/ingest`는 mint를 비동기로 쓸 때를 위해 남겨둔 대안 경로다.)

**저장 위치**: 이미지는 이 랩탑의 `teller.storage-root` 아래에만 저장한다(클라우드 스토리지 미사용).
DB에는 경로와 메타데이터만 둔다.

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
| `MINT_URL` | (없음) | mint 워커 주소 (예: `https://ledger-mint-xxx.run.app`). 비면 스케줄 생성 건너뜀 |
| `MINT_TOKEN` | (없음) | mint의 `MINT_WORKER_TOKEN`과 같은 값 |
| `MINT_TIMEOUT_MIN` | `20` | 이 시간을 넘기면 실패 처리 후 주제를 PENDING으로 회수 |
| `TELLER_SCHEDULE` | `false` | 자동 생성 스케줄 on/off. **배포 시 true** |
| `TELLER_CRON` | `0 0 9 * * *` | 생성 시각 (KST) |
| `SLACK_WEBHOOK_URL` | (없음) | 실패·회수·완료 알림. 비면 로그만 남김 |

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
