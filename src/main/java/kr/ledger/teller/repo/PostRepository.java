package kr.ledger.teller.repo;

import java.util.List;
import java.util.Optional;
import kr.ledger.teller.domain.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, Long> {

    Optional<Post> findByJobId(String jobId);

    List<Post> findAllByOrderByCreatedAtDesc();

    List<Post> findAllByOrderByCreatedAtAsc();

    /** 시리즈별 집계 (통계 화면) */
    @Query("""
            select coalesce(p.series, '(미지정)') as series,
                   count(p) as postCount,
                   sum(p.saves) as totalSaves,
                   sum(p.likes) as totalLikes,
                   sum(p.comments) as totalComments,
                   sum(p.reach) as totalReach
            from Post p
            group by p.series
            order by sum(p.saves) desc
            """)
    List<SeriesStat> aggregateBySeries();

    interface SeriesStat {
        String getSeries();
        long getPostCount();
        long getTotalSaves();
        long getTotalLikes();
        long getTotalComments();
        long getTotalReach();
    }
}
