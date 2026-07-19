package kr.ledger.teller.service;

import java.util.List;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.repo.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 통계·추이 화면용 집계. */
@Service
public class StatsService {

    private final PostRepository posts;

    public StatsService(PostRepository posts) {
        this.posts = posts;
    }

    public record Totals(long postCount, long likes, long saves, long comments, long reach,
                         Double avgSaves, Double saveRate) {}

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

    /** 추이 차트 데이터 — 생성순 게시물별 지표 */
    @Transactional(readOnly = true)
    public List<Post> timeline() {
        return posts.findAllByOrderByCreatedAtAsc();
    }
}
