package kr.ledger.teller.service;

import java.util.EnumSet;
import java.util.List;
import kr.ledger.teller.api.IngestRequest;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.domain.PostStatus;
import kr.ledger.teller.domain.TopicStatus;
import kr.ledger.teller.repo.PostRepository;
import kr.ledger.teller.repo.TopicRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * mint 콜백 수신 처리: 이미지 파일 저장 + Post upsert(job_id 멱등) + 소재 큐 상태 연동.
 */
@Service
public class IngestService {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final PostRepository posts;
    private final TopicRepository topics;
    private final StorageService storage;

    public IngestService(PostRepository posts, TopicRepository topics, StorageService storage) {
        this.posts = posts;
        this.topics = topics;
        this.storage = storage;
    }

    @Transactional
    public Post ingest(IngestRequest req) {
        // job_id 기준 upsert — 콜백이 중복/재시도로 와도 안전
        Post post = posts.findByJobId(req.jobId()).orElseGet(() -> new Post(req.jobId(), req.topic()));
        post.setTopicTitle(req.topic());
        post.setStatus(PostStatus.fromMint(req.status()));
        post.setSeries(req.series());
        post.setEp(req.ep());
        post.setTheme(req.theme());
        post.setCaption(req.caption());
        post.setHashtags(req.hashtags() == null ? null : String.join(" ", req.hashtags()));
        post.setReviewMd(req.reviewMd());
        post.setReviewIssues(req.reviewIssues() == null || req.reviewIssues().isEmpty()
                ? null : String.join("\n", req.reviewIssues()));
        post.setError(req.error());
        post.setAttempts(req.attempts());
        post.setAsOf(req.asOf());            // 외부 사실 기준 시점 ("2026년 7월 기준")
        post.setFactBrief(req.factBrief());  // 웹 검색으로 확인한 팩트 브리프 (검수 근거)

        // 이미지 → 파일시스템, DB엔 경로만
        List<IngestRequest.ImagePayload> images = req.images();
        if (images != null && !images.isEmpty()) {
            var files = images.stream()
                    .map(i -> new StorageService.ImageFile(i.filename(), i.data()))
                    .toList();
            var dir = storage.storeImages(req.topic(), files);
            post.setStorageDir(dir.toString());
            post.setSlideCount(files.size());
        } else if (req.slideCount() != null) {
            post.setSlideCount(req.slideCount());
        }

        // 같은 제목의 진행 중 소재가 큐에 있으면 상태 연동 (GENERATING/PENDING → GENERATED)
        if (post.getStatus() != PostStatus.FAILED) {
            topics.findFirstByTitleAndStatusIn(req.topic(),
                            EnumSet.of(TopicStatus.PENDING, TopicStatus.GENERATING))
                    .ifPresent(t -> {
                        t.setStatus(TopicStatus.GENERATED);
                        post.setTopicId(t.getId());
                    });
        }

        Post saved = posts.save(post);
        log.info("콜백 수신: job={} status={} slides={} dir={}",
                saved.getJobId(), saved.getStatus(), saved.getSlideCount(), saved.getStorageDir());
        return saved;
    }
}
