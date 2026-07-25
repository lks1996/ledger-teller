package kr.ledger.teller.service;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import kr.ledger.teller.api.IngestRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * mint 워커 호출 — <b>동기</b> 방식.
 * 생성이 끝날 때까지 응답을 기다렸다가 결과(이미지 base64 포함)를 그대로 받는다.
 *
 * 왜 동기인가: 결과가 이 응답 하나로 전달되므로 별도 콜백 경로가 없다.
 * 즉 랩탑이 외부에서 접근 가능해야 할 이유도, 콜백 유실로 산출물이 증발할 경로도 사라진다.
 * 실패는 예외로 즉시 드러나고, 호출자가 주제를 PENDING으로 되돌린다.
 */
@Service
public class MintClient {

    private static final Logger log = LoggerFactory.getLogger(MintClient.class);

    private final RestClient http;
    private final String baseUrl;
    private final String token;

    public MintClient(@Value("${teller.mint.base-url:}") String baseUrl,
                      @Value("${teller.mint.token:}") String token,
                      @Value("${teller.mint.timeout-minutes:20}") long timeoutMinutes) {
        this.baseUrl = baseUrl;
        this.token = token;
        // 생성에 수 분이 걸리므로 읽기 타임아웃을 넉넉히. 이 값이 곧 '무응답 판정' 시한이다.
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(15));
        factory.setReadTimeout(Duration.ofMinutes(timeoutMinutes));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public boolean isConfigured() {
        return baseUrl != null && !baseUrl.isBlank();
    }

    /**
     * 한 편 생성을 요청하고 완료될 때까지 대기.
     * @throws org.springframework.web.client.RestClientException 통신·타임아웃·5xx
     */
    public IngestRequest generate(String jobId, String topic, String series, String angle, Integer ep) {
        Map<String, Object> body = new HashMap<>();
        body.put("job_id", jobId);
        body.put("topic", topic);
        if (series != null) body.put("series", series);
        if (angle != null) body.put("angle", angle);
        if (ep != null) body.put("ep", ep);

        log.info("[{}] mint 생성 요청 — 주제: {}", jobId, topic);
        var spec = http.post().uri(baseUrl + "/generate").body(body);
        if (token != null && !token.isBlank()) {
            spec = spec.header("Authorization", "Bearer " + token);
        }
        return spec.retrieve().body(IngestRequest.class);
    }
}
