package kr.ledger.teller.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.List;

/** 생성된 캐러셀 한 편. 이미지는 파일시스템(storageDir), DB엔 메타데이터·지표만. */
@Entity
@Table(name = "post")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** mint job_id — 콜백 멱등키 (중복/재시도 콜백은 upsert 처리) */
    @Column(name = "job_id", nullable = false, unique = true, length = 64)
    private String jobId;

    @Column(name = "topic_id")
    private Long topicId;

    @Column(name = "topic_title", nullable = false, length = 200)
    private String topicTitle;

    @Column(length = 100)
    private String series;

    private Integer ep;

    @Column(length = 30)
    private String theme;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostStatus status;

    @Column(columnDefinition = "text")
    private String caption;

    /** 공백 구분 해시태그 문자열 */
    @Column(columnDefinition = "text")
    private String hashtags;

    @Column(name = "review_md", columnDefinition = "text")
    private String reviewMd;

    /** 검수 미통과 사유 (줄바꿈 구분) */
    @Column(name = "review_issues", columnDefinition = "text")
    private String reviewIssues;

    @Column(columnDefinition = "text")
    private String error;

    /** 외부 사실(법정 한도·세율 등) 기준 시점 — "2026년 7월 기준". 외부 사실 미사용 시 null */
    @Column(name = "as_of", length = 50)
    private String asOf;

    /** mint가 웹 검색으로 확인한 팩트 브리프 (검수 근거 보존) */
    @Column(name = "fact_brief", columnDefinition = "text")
    private String factBrief;

    @Column(name = "slide_count", nullable = false)
    private int slideCount;

    private Integer attempts;

    @Column(name = "storage_dir", length = 400)
    private String storageDir;

    // ── 성과 지표 (사람이 수동 입력) ──
    private int likes;
    private int saves;
    private int comments;
    private int reach;

    @Column(name = "metrics_updated_at")
    private LocalDateTime metricsUpdatedAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Post() {}

    public Post(String jobId, String topicTitle) {
        this.jobId = jobId;
        this.topicTitle = topicTitle;
        this.status = PostStatus.FAILED;
    }

    /** 상세 화면 이미지 URL 목록 (slide_01..NN) */
    public List<String> slideUrls() {
        return java.util.stream.IntStream.rangeClosed(1, slideCount)
                .mapToObj(i -> "/media/%d/slide_%02d.png".formatted(id, i))
                .toList();
    }

    public String thumbnailUrl() {
        return slideCount > 0 ? "/media/%d/slide_01.png".formatted(id) : null;
    }

    /** 도달 대비 저장률(%) — 스펙 §9-3 핵심 KPI */
    public Double saveRate() {
        return reach > 0 ? saves * 100.0 / reach : null;
    }

    public Long getId() { return id; }
    public String getJobId() { return jobId; }
    public Long getTopicId() { return topicId; }
    public String getTopicTitle() { return topicTitle; }
    public String getSeries() { return series; }
    public Integer getEp() { return ep; }
    public String getTheme() { return theme; }
    public PostStatus getStatus() { return status; }
    public String getCaption() { return caption; }
    public String getHashtags() { return hashtags; }
    public String getReviewMd() { return reviewMd; }
    public String getReviewIssues() { return reviewIssues; }
    public String getError() { return error; }
    public String getAsOf() { return asOf; }
    public String getFactBrief() { return factBrief; }
    public int getSlideCount() { return slideCount; }
    public Integer getAttempts() { return attempts; }
    public String getStorageDir() { return storageDir; }
    public int getLikes() { return likes; }
    public int getSaves() { return saves; }
    public int getComments() { return comments; }
    public int getReach() { return reach; }
    public LocalDateTime getMetricsUpdatedAt() { return metricsUpdatedAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setTopicId(Long topicId) { this.topicId = topicId; }
    public void setTopicTitle(String topicTitle) { this.topicTitle = topicTitle; }
    public void setSeries(String series) { this.series = series; }
    public void setEp(Integer ep) { this.ep = ep; }
    public void setTheme(String theme) { this.theme = theme; }
    public void setStatus(PostStatus status) { this.status = status; }
    public void setCaption(String caption) { this.caption = caption; }
    public void setHashtags(String hashtags) { this.hashtags = hashtags; }
    public void setReviewMd(String reviewMd) { this.reviewMd = reviewMd; }
    public void setReviewIssues(String reviewIssues) { this.reviewIssues = reviewIssues; }
    public void setError(String error) { this.error = error; }
    public void setAsOf(String asOf) { this.asOf = asOf; }
    public void setFactBrief(String factBrief) { this.factBrief = factBrief; }
    public void setSlideCount(int slideCount) { this.slideCount = slideCount; }
    public void setAttempts(Integer attempts) { this.attempts = attempts; }
    public void setStorageDir(String storageDir) { this.storageDir = storageDir; }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }

    /**
     * 목록·카드 화면용 <b>최신값 캐시</b> 갱신.
     * 진짜 이력은 post_metric 스냅샷에 쌓이며(추이 계산의 정본), 이 값들은 그 최신 한 줄의 사본이다.
     */
    public void updateMetrics(int likes, int saves, int comments, int reach) {
        this.likes = likes;
        this.saves = saves;
        this.comments = comments;
        this.reach = reach;
        this.metricsUpdatedAt = LocalDateTime.now();
    }
}
