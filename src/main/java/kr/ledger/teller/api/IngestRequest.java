package kr.ledger.teller.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * mint 워커 콜백 페이로드 (proj/mint/dashboard.py의 전달 계약과 1:1).
 * JSON은 snake_case(job_id 등) — @JsonProperty로 명시 매핑
 * (Boot 4 = Jackson 3라 databind의 네이밍 전략 대신 버전 무관한 annotations만 사용).
 */
@JsonIgnoreProperties(ignoreUnknown = true)   // outdir·slides 등 클라우드 로컬 경로는 무시
public record IngestRequest(
        @JsonProperty("job_id") @NotBlank String jobId,
        @NotBlank String topic,
        @NotBlank String status,      // generated / needs_review / failed
        @JsonProperty("slide_count") Integer slideCount,
        String theme,
        String series,
        Integer ep,
        String caption,
        List<String> hashtags,
        @JsonProperty("review_md") String reviewMd,
        Integer attempts,
        @JsonProperty("review_issues") List<String> reviewIssues,
        String error,
        @JsonProperty("as_of") String asOf,
        @JsonProperty("fact_brief") String factBrief,
        List<ImagePayload> images
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ImagePayload(String filename, String data) {}
}
