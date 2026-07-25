package kr.ledger.teller.repo;

import java.util.List;
import kr.ledger.teller.domain.PostMetric;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostMetricRepository extends JpaRepository<PostMetric, Long> {

    /** 한 게시물의 측정 이력 (오래된 순 — 추이 표시용) */
    List<PostMetric> findByPostIdOrderByMeasuredAtAsc(Long postId);

    /** 전체 스냅샷 (통계 화면 추이 차트용) */
    List<PostMetric> findAllByOrderByMeasuredAtAsc();
}
