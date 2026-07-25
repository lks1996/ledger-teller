package kr.ledger.teller.api;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import kr.ledger.teller.config.TellerProps;
import kr.ledger.teller.domain.Post;
import kr.ledger.teller.service.IngestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * mint 워커 콜백 수신 엔드포인트.
 * 폼 로그인 대신 Bearer 공유 시크릿(TELLER_INGEST_TOKEN)으로 검증 —
 * DDNS 공개 주소로 노출되는 유일한 무인 API라 토큰 필수(배포 시).
 */
@RestController
@RequestMapping("/api")
public class IngestController {

    private final IngestService ingest;
    private final TellerProps props;

    public IngestController(IngestService ingest, TellerProps props) {
        this.ingest = ingest;
        this.props = props;
    }

    @PostMapping("/ingest")
    public ResponseEntity<?> ingest(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @Valid @RequestBody IngestRequest req) {

        String token = props.ingestToken();
        if (token != null && !token.isBlank() && !tokenMatches(token, auth)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "unauthorized"));
        }

        Post post = ingest.ingest(req);
        return ResponseEntity.ok(Map.of(
                "post_id", post.getId(),
                "job_id", post.getJobId(),
                "status", post.getStatus().name()));
    }

    /**
     * 상수 시간 비교 — 일반 equals()는 첫 불일치에서 즉시 반환하므로,
     * 응답 시간 차이로 토큰을 한 글자씩 좁혀 들어갈 여지를 남긴다.
     */
    private boolean tokenMatches(String token, String authHeader) {
        if (authHeader == null) return false;
        return MessageDigest.isEqual(
                ("Bearer " + token).getBytes(StandardCharsets.UTF_8),
                authHeader.getBytes(StandardCharsets.UTF_8));
    }
}
