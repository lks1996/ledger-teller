package kr.ledger.teller.web;

import java.time.format.DateTimeFormatter;
import java.util.List;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.service.StatsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 통계·추이 화면. */
@Controller
public class StatsController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM-dd");

    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/stats")
    public String stats(Model model) {
        model.addAttribute("totals", stats.totals());
        model.addAttribute("seriesStats", stats.bySeries());

        // 추이 차트 (Chart.js) — 생성순 게시물별 저장·좋아요·도달
        List<Post> timeline = stats.timeline();
        model.addAttribute("chartLabels", timeline.stream()
                .map(p -> p.getCreatedAt().format(DATE) + " " + shorten(p.getTopicTitle())).toList());
        model.addAttribute("chartSaves", timeline.stream().map(Post::getSaves).toList());
        model.addAttribute("chartLikes", timeline.stream().map(Post::getLikes).toList());
        model.addAttribute("chartReach", timeline.stream().map(Post::getReach).toList());
        return "stats/index";
    }

    private String shorten(String s) {
        return s.length() > 10 ? s.substring(0, 10) + "…" : s;
    }
}
