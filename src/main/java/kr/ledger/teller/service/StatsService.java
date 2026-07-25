package kr.ledger.teller.service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.domain.PostMetric;
import kr.ledger.teller.repo.PostMetricRepository;
import kr.ledger.teller.repo.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 통계·추이 집계. 추이는 post_metric 스냅샷에서 나온다(덮어쓴 최신값이 아니라). */
@Service
public class StatsService {

    private final PostRepository posts;
    private final PostMetricRepository metrics;
    private final MetricService metricService;

    public StatsService(PostRepository posts, PostMetricRepository metrics, MetricService metricService) {
        this.posts = posts;
        this.metrics = metrics;
        this.metricService = metricService;
    }

    public record Totals(long postCount, long likes, long saves, long comments, long reach,
                         Double avgSaves, Double saveRate) {}

    /** 게시물별 초기 24시간 성과 — 알고리즘이 가장 크게 보는 구간 */
    public record EarlyPerf(String topic, LocalDate date, Integer saves, Double saveRate) {}

    /** 측정일별 스냅샷 합계 (추이 차트용) */
    public record TrendPoint(String date, long saves, long likes, long reach) {}

    @Transactional(readOnly = true)
    public Totals totals() {
        List<Post> all = posts.findAll();
        long likes = all.stream().mapToLong(Post::getLikes).sum();
        long saves = all.stream().mapToLong(Post::getSaves).sum();
        long comments = all.stream().mapToLong(Post::getComments).sum();
        long reach = all.stream().mapToLong(Post::getReach).sum();
        return new Totals(all.size(), likes, saves, comments, reach,
                all.isEmpty() ? null : (double) saves / all.size(),
                reach > 0 ? saves * 100.0 / reach : null);
    }

    @Transactional(readOnly = true)
    public List<PostRepository.SeriesStat> bySeries() {
        return posts.aggregateBySeries();
    }

    /**
     * 측정일 기준 추이 — 같은 날 여러 게시물을 측정했으면 그날의 최신 스냅샷들을 합산한다.
     * 스냅샷이 쌓일수록 "시간이 지나며 저장이 계속 붙는지"가 드러난다.
     */
    @Transactional(readOnly = true)
    public List<TrendPoint> trend() {
        Map<String, Map<Long, PostMetric>> byDate = new TreeMap<>();
        for (PostMetric m : metrics.findAllByOrderByMeasuredAtAsc()) {
            byDate.computeIfAbsent(m.getMeasuredAt().toLocalDate().toString(), k -> new TreeMap<>())
                    .put(m.getPostId(), m);   // 같은 날·같은 게시물이면 나중 값이 덮음
        }
        List<TrendPoint> out = new ArrayList<>();
        byDate.forEach((date, perPost) -> out.add(new TrendPoint(date,
                perPost.values().stream().mapToLong(PostMetric::getSaves).sum(),
                perPost.values().stream().mapToLong(PostMetric::getLikes).sum(),
                perPost.values().stream().mapToLong(PostMetric::getReach).sum())));
        return out;
    }

    /** 게시물별 초기 24시간 저장 성과 (해당 구간 스냅샷이 있는 게시물만) */
    @Transactional(readOnly = true)
    public List<EarlyPerf> early24h() {
        Map<Long, List<PostMetric>> byPost = metrics.findAllByOrderByMeasuredAtAsc().stream()
                .collect(Collectors.groupingBy(PostMetric::getPostId));
        List<EarlyPerf> out = new ArrayList<>();
        for (Post p : posts.findAllByOrderByCreatedAtAsc()) {
            List<PostMetric> h = byPost.get(p.getId());
            if (h == null || h.isEmpty()) continue;
            PostMetric m = metricService.snapshotWithin(p, h, Duration.ofHours(24));
            if (m == null) continue;
            out.add(new EarlyPerf(p.getTopicTitle(),
                    (p.getPublishedAt() != null ? p.getPublishedAt() : p.getCreatedAt()).toLocalDate(),
                    m.getSaves(), m.saveRate()));
        }
        return out;
    }
}
