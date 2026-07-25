package kr.ledger.teller.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import kr.ledger.teller.domain.Topic;
import kr.ledger.teller.domain.TopicStatus;
import kr.ledger.teller.repo.TopicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 소재 상태 전이 전담 — PENDING ↔ GENERATING 사이의 짧은 트랜잭션만 담당한다.
 * 스케줄러와 분리한 이유: ① 같은 빈 안에서 @Transactional 메서드를 호출하면 프록시를 타지 않아
 * 트랜잭션이 걸리지 않는다 ② mint 호출(수 분)을 트랜잭션 안에 두면 커넥션을 오래 붙잡는다.
 */
@Service
public class TopicWorkflow {

    private final TopicRepository topics;

    public TopicWorkflow(TopicRepository topics) {
        this.topics = topics;
    }

    /** 다음 처리할 소재 1건 (스펙 §9-1: 실행당 pending 1건만) */
    @Transactional(readOnly = true)
    public Optional<Topic> nextPending() {
        return topics.findByStatusInOrderByCreatedAtAsc(EnumSet.of(TopicStatus.PENDING))
                .stream().findFirst();
    }

    /** PENDING → GENERATING (발송 시각 기록). 이미 다른 상태면 비어 있는 Optional. */
    @Transactional
    public Optional<Topic> dispatch(Long topicId) {
        return topics.findById(topicId)
                .filter(t -> t.getStatus() == TopicStatus.PENDING)
                .map(t -> { t.markDispatched(); return t; });
    }

    /** 실패·타임아웃 → PENDING 복귀 (같은 주제로 다음 회차에 재시도 가능) */
    @Transactional
    public void requeue(Long topicId, String reason) {
        topics.findById(topicId).ifPresent(t -> t.requeue(reason));
    }

    /**
     * 타임아웃을 넘긴 GENERATING 주제를 회수해 목록으로 반환.
     * 없으면 빈 목록 — 이 안전망이 없으면 GENERATING 무덤이 쌓여 큐가 말라죽는다.
     */
    @Transactional
    public List<Topic> reclaimStuck(long timeoutMinutes) {
        LocalDateTime deadline = LocalDateTime.now().minus(Duration.ofMinutes(timeoutMinutes));
        List<Topic> reclaimed = new ArrayList<>();
        for (Topic t : topics.findByStatusInOrderByCreatedAtAsc(EnumSet.of(TopicStatus.GENERATING))) {
            if (t.getDispatchedAt() != null && t.getDispatchedAt().isBefore(deadline)) {
                t.requeue("%d분 무응답으로 자동 회수".formatted(timeoutMinutes));
                reclaimed.add(t);
            }
        }
        return reclaimed;
    }
}
