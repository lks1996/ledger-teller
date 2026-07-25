package kr.ledger.teller.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.domain.PostMetric;
import kr.ledger.teller.repo.PostMetricRepository;
import kr.ledger.teller.repo.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지표 입력·조회 — 입력할 때마다 스냅샷을 <b>추가</b>하고(이력 보존),
 * Post의 컬럼은 목록 화면용 최신값 캐시로 함께 갱신한다.
 */
@Service
public class MetricService {

    private final PostRepository posts;
    private final PostMetricRepository metrics;

    public MetricService(PostRepository posts, PostMetricRepository metrics) {
        this.posts = posts;
        this.metrics = metrics;
    }

    /** 측정값 한 건 기록. measuredAt을 안 주면 현재 시각. */
    @Transactional
    public void record(Long postId, LocalDateTime measuredAt,
                       int likes, int saves, int comments, int reach, String note) {
        LocalDateTime at = measuredAt != null ? measuredAt : LocalDateTime.now();
        metrics.save(new PostMetric(postId, at, likes, saves, comments, reach, note));
        posts.findById(postId).ifPresent(p -> p.updateMetrics(likes, saves, comments, reach));
    }

    @Transactional(readOnly = true)
    public List<PostMetric> history(Long postId) {
        return metrics.findByPostIdOrderByMeasuredAtAsc(postId);
    }

    /**
     * 발행 후 경과 시간이 지정 시간 이내인 첫 스냅샷 — "초기 24시간 저장률" 같은 KPI용.
     * 발행 시각이 없거나 해당 구간 측정이 없으면 null.
     */
    public PostMetric snapshotWithin(Post post, List<PostMetric> history, Duration window) {
        LocalDateTime base = post.getPublishedAt() != null ? post.getPublishedAt() : post.getCreatedAt();
        LocalDateTime limit = base.plus(window);
        return history.stream()
                .filter(m -> !m.getMeasuredAt().isAfter(limit))
                .reduce((a, b) -> b)     // 구간 내 마지막 측정
                .orElse(null);
    }
}
