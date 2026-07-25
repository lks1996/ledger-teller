package kr.ledger.teller.web;

import kr.ledger.teller.service.StatsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 통계·추이 화면. */
@Controller
public class StatsController {

    private final StatsService stats;

    public StatsController(StatsService stats) {
        this.stats = stats;
    }

    @GetMapping("/stats")
    public String stats(Model model) {
        model.addAttribute("totals", stats.totals());
        model.addAttribute("seriesStats", stats.bySeries());
        model.addAttribute("early24h", stats.early24h());

        // 추이 차트 — 측정일별 스냅샷 합계 (같은 게시물을 여러 번 측정할수록 정밀해짐)
        var trend = stats.trend();
        model.addAttribute("chartLabels", trend.stream().map(StatsService.TrendPoint::date).toList());
        model.addAttribute("chartSaves", trend.stream().map(StatsService.TrendPoint::saves).toList());
        model.addAttribute("chartLikes", trend.stream().map(StatsService.TrendPoint::likes).toList());
        model.addAttribute("chartReach", trend.stream().map(StatsService.TrendPoint::reach).toList());
        return "stats/index";
    }
}
