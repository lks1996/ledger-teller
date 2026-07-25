package kr.ledger.teller.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** 소재 큐 항목 (queue/topics.json의 DB 이관판). */
@Entity
@Table(name = "topic")
public class Topic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 100)
    private String series;

    @Column(length = 200)
    private String angle;

    @Column(nullable = false, length = 50)
    private String source = "manual";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TopicStatus status = TopicStatus.PENDING;

    @Column(columnDefinition = "text")
    private String note;

    /** mint에 생성을 요청한 시각. GENERATING으로 멈춘 주제를 회수하는 기준 */
    @Column(name = "dispatched_at")
    private LocalDateTime dispatchedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected Topic() {}

    public Topic(String title, String series, String angle, String source, String note) {
        this.title = title;
        this.series = series;
        this.angle = angle;
        if (source != null && !source.isBlank()) this.source = source;
        this.note = note;
    }

    @PreUpdate
    void onUpdate() { this.updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getSeries() { return series; }
    public String getAngle() { return angle; }
    public String getSource() { return source; }
    public TopicStatus getStatus() { return status; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public LocalDateTime getDispatchedAt() { return dispatchedAt; }

    public void setStatus(TopicStatus status) { this.status = status; }
    public void setNote(String note) { this.note = note; }

    /** mint에 생성 요청 — GENERATING으로 전이하고 발송 시각을 남긴다 */
    public void markDispatched() {
        this.status = TopicStatus.GENERATING;
        this.dispatchedAt = LocalDateTime.now();
    }

    /** 타임아웃·실패로 회수 — 다시 뽑히도록 PENDING으로 되돌린다 */
    public void requeue(String reason) {
        this.status = TopicStatus.PENDING;
        this.dispatchedAt = null;
        this.note = reason;
    }
}
