package kr.ledger.teller.web;

import java.time.LocalDateTime;
import java.util.List;
import kr.ledger.teller.config.TellerProps;
import kr.ledger.teller.service.MetricService;
import org.springframework.format.annotation.DateTimeFormat;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.domain.PostStatus;
import kr.ledger.teller.domain.TopicStatus;
import kr.ledger.teller.repo.PostRepository;
import kr.ledger.teller.repo.TopicRepository;
import kr.ledger.teller.service.StatsService;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/** 게시판 — 인스타 프로필 스타일 그리드 + 게시물 상세(캐러셀·지표 입력). */
@Controller
public class PostController {

    private final PostRepository posts;
    private final TopicRepository topics;
    private final StatsService stats;
    private final MetricService metricService;
    private final TellerProps props;

    public PostController(PostRepository posts, TopicRepository topics, StatsService stats,
                          MetricService metricService, TellerProps props) {
        this.posts = posts;
        this.topics = topics;
        this.stats = stats;
        this.metricService = metricService;
        this.props = props;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/posts";
    }

    @GetMapping("/posts")
    public String grid(Model model) {
        List<Post> all = posts.findAllByOrderByCreatedAtDesc();
        model.addAttribute("posts", all);
        model.addAttribute("handle", props.handle());
        model.addAttribute("totals", stats.totals());
        return "posts/grid";
    }

    @GetMapping("/posts/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Post post = posts.findById(id)
                .orElseThrow(() -> new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        model.addAttribute("post", post);
        model.addAttribute("slides", post.slideUrls());
        model.addAttribute("hashtagList",
                post.getHashtags() == null ? List.of() : List.of(post.getHashtags().split("\\s+")));
        model.addAttribute("metricHistory", metricService.history(id));
        return "posts/detail";
    }

    /**
     * 성과 지표 수동 입력 — 덮어쓰지 않고 <b>스냅샷을 추가</b>한다.
     * 같은 게시물을 D+1 / D+7 / D+30에 여러 번 입력하면 그 궤적이 추이로 남는다.
     */
    @PostMapping("/posts/{id}/metrics")
    public String recordMetrics(@PathVariable Long id,
                                @RequestParam int likes, @RequestParam int saves,
                                @RequestParam int comments, @RequestParam int reach,
                                @RequestParam(required = false)
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime measuredAt,
                                @RequestParam(required = false) String note) {
        metricService.record(id, measuredAt, likes, saves, comments, reach, note);
        return "redirect:/posts/" + id;
    }

    /** 발행 처리 — 연결된 소재도 PUBLISHED로 함께 전이 */
    @PostMapping("/posts/{id}/publish")
    @Transactional
    public String publish(@PathVariable Long id) {
        posts.findById(id).ifPresent(p -> {
            p.setStatus(PostStatus.PUBLISHED);
            p.setPublishedAt(LocalDateTime.now());
            if (p.getTopicId() != null) {
                topics.findById(p.getTopicId()).ifPresent(t -> t.setStatus(TopicStatus.PUBLISHED));
            }
        });
        return "redirect:/posts/" + id;
    }
}
