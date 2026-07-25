-- V2: 지표 스냅샷(추이) + 생성 디스패치 추적 + 팩트 기준일
--
-- 왜: post 행에 지표를 덮어쓰면 마지막 값만 남아 '추이'가 원리적으로 불가능하다.
--     측정할 때마다 한 줄씩 쌓아야 "발행 후 24시간 저장률" 같은 시간축 KPI가 나온다.
--     post의 likes/saves/... 컬럼은 목록 화면용 '최신값 캐시'로 남긴다.

CREATE TABLE post_metric (
    id          BIGSERIAL PRIMARY KEY,
    post_id     BIGINT    NOT NULL REFERENCES post (id) ON DELETE CASCADE,
    measured_at TIMESTAMP NOT NULL,          -- 측정 시점 (사람이 입력)
    likes       INT       NOT NULL DEFAULT 0,
    saves       INT       NOT NULL DEFAULT 0,
    comments    INT       NOT NULL DEFAULT 0,
    reach       INT       NOT NULL DEFAULT 0,
    note        VARCHAR(200),
    created_at  TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_post_metric_post ON post_metric (post_id, measured_at);

-- 기존 입력값이 있으면 첫 스냅샷으로 이관 (지금은 0건이지만 재실행 안전하게)
INSERT INTO post_metric (post_id, measured_at, likes, saves, comments, reach, note)
SELECT id, COALESCE(metrics_updated_at, created_at), likes, saves, comments, reach, '마이그레이션 이관'
FROM post
WHERE likes > 0 OR saves > 0 OR comments > 0 OR reach > 0;

-- 소재 디스패치 추적: GENERATING 상태로 멈춘 주제를 회수하려면 '언제 보냈는지'가 필요
ALTER TABLE topic ADD COLUMN dispatched_at TIMESTAMP;

-- 외부 사실(법정 한도·세율 등) 기준 시점 — mint의 팩트 브리프 결과
ALTER TABLE post ADD COLUMN as_of VARCHAR(50);
ALTER TABLE post ADD COLUMN fact_brief TEXT;
