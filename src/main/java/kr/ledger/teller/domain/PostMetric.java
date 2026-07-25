package kr.ledger.teller.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * 게시물 지표 스냅샷 — 측정할 때마다 한 줄씩 쌓는다(덮어쓰지 않음).
 * 같은 게시물을 D+1 / D+7 / D+30에 입력하면 그 궤적이 남아
 * "발행 후 24시간 저장률" 같은 시간축 KPI를 계산할 수 있다.
 */
@Entity
@Table(name = "post_metric")
public class PostMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    /** 측정 시점 (사람이 인스타에서 숫자를 본 시각) */
    @Column(name = "measured_at", nullable = false)
    private LocalDateTime measuredAt;

    private int likes;
    private int saves;
    private int comments;
    private int reach;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected PostMetric() {}

    public PostMetric(Long postId, LocalDateTime measuredAt,
                      int likes, int saves, int comments, int reach, String note) {
        this.postId = postId;
        this.measuredAt = measuredAt;
        this.likes = likes;
        this.saves = saves;
        this.comments = comments;
        this.reach = reach;
        this.note = note;
    }

    /** 도달 대비 저장률(%) */
    public Double saveRate() {
        return reach > 0 ? saves * 100.0 / reach : null;
    }

    public Long getId() { return id; }
    public Long getPostId() { return postId; }
    public LocalDateTime getMeasuredAt() { return measuredAt; }
    public int getLikes() { return likes; }
    public int getSaves() { return saves; }
    public int getComments() { return comments; }
    public int getReach() { return reach; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
