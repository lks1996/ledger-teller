package kr.ledger.teller.web;

import java.util.EnumSet;
import kr.ledger.teller.domain.Topic;
import kr.ledger.teller.domain.TopicStatus;
import kr.ledger.teller.repo.TopicRepository;
import kr.ledger.teller.service.GenerationScheduler;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 소재 큐 관리 — 남은 주제(대기·생성중)와 완료된 주제(생성·발행·탈락) 조회, 등록, 상태 변경. */
@Controller
@RequestMapping("/topics")
public class TopicController {

    private final TopicRepository topics;
    private final GenerationScheduler scheduler;
    private final TaskExecutor executor;

    public TopicController(TopicRepository topics, GenerationScheduler scheduler,
                           @Qualifier("applicationTaskExecutor") TaskExecutor executor) {
        this.topics = topics;
        this.scheduler = scheduler;
        this.executor = executor;
    }

    /** 지금 생성 — mint 호출이 수 분 걸리므로 백그라운드로 던지고 즉시 목록으로 돌아간다. */
    @PostMapping("/{id}/generate")
    public String generateNow(@PathVariable Long id) {
        executor.execute(() -> scheduler.runNow(id));
        return "redirect:/topics";
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("remaining",
                topics.findByStatusInOrderByCreatedAtAsc(
                        EnumSet.of(TopicStatus.PENDING, TopicStatus.GENERATING)));
        model.addAttribute("done",
                topics.findByStatusInOrderByUpdatedAtDesc(
                        EnumSet.of(TopicStatus.GENERATED, TopicStatus.PUBLISHED, TopicStatus.REJECTED)));
        model.addAttribute("statuses", TopicStatus.values());
        return "topics/list";
    }

    @PostMapping
    public String add(@RequestParam String title,
                      @RequestParam(required = false) String series,
                      @RequestParam(required = false) String angle,
                      @RequestParam(required = false) String note) {
        if (!title.isBlank()) {
            topics.save(new Topic(title.trim(), emptyToNull(series), emptyToNull(angle), "manual", emptyToNull(note)));
        }
        return "redirect:/topics";
    }

    @PostMapping("/{id}/status")
    @Transactional
    public String changeStatus(@PathVariable Long id, @RequestParam TopicStatus status,
                               @RequestParam(required = false) String note) {
        topics.findById(id).ifPresent(t -> {
            t.setStatus(status);
            if (note != null && !note.isBlank()) t.setNote(note);
        });
        return "redirect:/topics";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id) {
        topics.deleteById(id);
        return "redirect:/topics";
    }

    private String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
