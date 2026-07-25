package kr.ledger.teller.service;

import java.util.UUID;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.domain.PostStatus;
import kr.ledger.teller.domain.Topic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 생성 스케줄러 — 소재 큐에서 주제를 꺼내 mint에 맡기고, 멈춘 주제를 회수한다.
 *
 * 상태 흐름: PENDING → (디스패치) GENERATING → (결과 수신) GENERATED → PUBLISHED
 *            └ 실패·무응답 타임아웃 → PENDING 복귀 (같은 주제로 다음 회차 재시도)
 *
 * mint 호출은 동기라 결과가 응답으로 바로 온다. 트랜잭션은 TopicWorkflow가 짧게 나눠 갖고,
 * 수 분짜리 HTTP 호출은 트랜잭션 밖에서 수행한다.
 */
@Service
public class GenerationScheduler {

    private static final Logger log = LoggerFactory.getLogger(GenerationScheduler.class);

    private final TopicWorkflow workflow;
    private final MintClient mint;
    private final IngestService ingest;
    private final SlackNotifier slack;
    private final boolean enabled;
    private final long timeoutMinutes;

    public GenerationScheduler(TopicWorkflow workflow, MintClient mint, IngestService ingest,
                               SlackNotifier slack,
                               @Value("${teller.schedule.enabled:false}") boolean enabled,
                               @Value("${teller.mint.timeout-minutes:20}") long timeoutMinutes) {
        this.workflow = workflow;
        this.mint = mint;
        this.ingest = ingest;
        this.slack = slack;
        this.enabled = enabled;
        this.timeoutMinutes = timeoutMinutes;
    }

    /** 정해진 시각에 한 편 생성 (스펙 §9-1: 실행당 pending 1건만 처리) */
    @Scheduled(cron = "${teller.schedule.cron:0 0 9 * * *}", zone = "Asia/Seoul")
    public void scheduledRun() {
        if (!enabled) return;
        if (!mint.isConfigured()) {
            log.warn("mint base-url 미설정 — 생성 스케줄 건너뜀");
            return;
        }
        var next = workflow.nextPending();
        if (next.isEmpty()) {
            slack.warn("소재 큐가 비었습니다",
                    "생성할 PENDING 주제가 없어 이번 회차를 건너뜁니다. 대시보드에서 소재를 등록해 주세요.");
            return;
        }
        run(next.get().getId());
    }

    /** 대시보드 '지금 생성' 버튼용 — 스케줄과 동일 경로 */
    public void runNow(Long topicId) {
        run(topicId);
    }

    private void run(Long topicId) {
        String jobId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        Topic topic = workflow.dispatch(topicId).orElse(null);
        if (topic == null) {
            log.warn("디스패치 대상 아님 (id={}) — PENDING 상태가 아니거나 없음", topicId);
            return;
        }
        String title = topic.getTitle();

        try {
            // 동기 호출: 완료까지 대기하고 결과(이미지 포함)를 응답으로 직접 받는다 — 콜백 없음
            var result = mint.generate(jobId, title, topic.getSeries(), topic.getAngle(), null);
            Post post = ingest.ingest(result);   // 이미지 저장 + Post upsert + 소재 GENERATED 전이

            if (post.getStatus() == PostStatus.FAILED) {
                workflow.requeue(topicId, "mint 생성 실패: " + post.getError());
                slack.error("생성 실패",
                        "주제: %s\n사유: %s\n→ 주제를 PENDING으로 되돌렸습니다."
                                .formatted(title, post.getError()));
            } else if (post.getStatus() == PostStatus.NEEDS_REVIEW) {
                slack.warn("검수 미통과 — 사람 확인 필요",
                        "주제: %s (%d장)\n%s".formatted(title, post.getSlideCount(),
                                post.getReviewIssues() == null ? "" : post.getReviewIssues()));
            } else {
                slack.info("생성 완료",
                        "주제: %s (%d장, 시도 %s회)".formatted(title, post.getSlideCount(), post.getAttempts()));
            }
        } catch (Exception e) {
            // 타임아웃·네트워크 오류·mint 5xx → 주제를 큐로 되돌려 다음 회차에 재시도
            log.error("[{}] mint 호출 실패", jobId, e);
            workflow.requeue(topicId, "mint 호출 실패: " + e.getClass().getSimpleName());
            slack.error("mint 호출 실패",
                    "주제: %s\n오류: %s\n→ 주제를 PENDING으로 되돌렸습니다. 다음 회차에 재시도됩니다."
                            .formatted(title, e.toString()));
        }
    }

    /**
     * 멈춘 주제 회수 — GENERATING인 채로 타임아웃을 넘긴 주제를 PENDING으로 되돌린다.
     * teller 자신이 재시작돼 진행 중이던 호출을 잃은 경우까지 덮는 안전망.
     */
    @Scheduled(fixedDelayString = "${teller.schedule.reclaim-delay-ms:300000}")
    public void reclaimStuck() {
        for (Topic t : workflow.reclaimStuck(timeoutMinutes)) {
            log.warn("멈춘 주제 회수: #{} {}", t.getId(), t.getTitle());
            slack.error("생성 무응답 — 주제 회수",
                    "주제: %s\n%d분간 결과가 오지 않아 PENDING으로 되돌렸습니다."
                            .formatted(t.getTitle(), timeoutMinutes));
        }
    }
}
