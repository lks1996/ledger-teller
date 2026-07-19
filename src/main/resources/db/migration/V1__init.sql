-- V1: teller 초기 스키마 — 소재 큐(topic) + 게시물(post)

CREATE TABLE topic (
    id          BIGSERIAL PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    series      VARCHAR(100),
    angle       VARCHAR(200),
    source      VARCHAR(50)  NOT NULL DEFAULT 'manual',
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    note        TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE post (
    id                 BIGSERIAL PRIMARY KEY,
    job_id             VARCHAR(64)  NOT NULL UNIQUE,   -- mint 멱등키 (콜백 중복 안전)
    topic_id           BIGINT REFERENCES topic (id),
    topic_title        VARCHAR(200) NOT NULL,
    series             VARCHAR(100),
    ep                 INT,
    theme              VARCHAR(30),
    status             VARCHAR(20)  NOT NULL,          -- GENERATED / NEEDS_REVIEW / FAILED / PUBLISHED
    caption            TEXT,
    hashtags           TEXT,                           -- 공백 구분 문자열
    review_md          TEXT,
    review_issues      TEXT,                           -- 줄바꿈 구분
    error              TEXT,
    slide_count        INT          NOT NULL DEFAULT 0,
    attempts           INT,
    storage_dir        VARCHAR(400),                   -- 이미지 폴더 절대경로
    likes              INT          NOT NULL DEFAULT 0,
    saves              INT          NOT NULL DEFAULT 0,
    comments           INT          NOT NULL DEFAULT 0,
    reach              INT          NOT NULL DEFAULT 0,
    metrics_updated_at TIMESTAMP,
    published_at       TIMESTAMP,
    created_at         TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_post_created_at ON post (created_at DESC);
CREATE INDEX idx_topic_status ON topic (status);
