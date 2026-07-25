package kr.ledger.teller.service;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * 슬랙 알림 — 실패·회수처럼 사람이 알아야 할 사건만 보낸다.
 * webhook URL이 비어 있으면 로그만 남기고 조용히 통과(로컬 개발).
 * 알림 전송 실패가 본 작업을 깨뜨리지 않도록 모든 예외를 삼킨다.
 */
@Service
public class SlackNotifier {

    private static final Logger log = LoggerFactory.getLogger(SlackNotifier.class);

    private final RestClient http = RestClient.create();
    private final String webhookUrl;

    public SlackNotifier(@Value("${teller.slack.webhook-url:}") String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    public void error(String title, String detail) {
        send("🚨 *%s*\n%s".formatted(title, detail));
    }

    public void warn(String title, String detail) {
        send("⚠️ *%s*\n%s".formatted(title, detail));
    }

    public void info(String title, String detail) {
        send("✅ *%s*\n%s".formatted(title, detail));
    }

    private void send(String text) {
        if (webhookUrl == null || webhookUrl.isBlank()) {
            log.info("[슬랙 미설정] {}", text.replace("\n", " | "));
            return;
        }
        try {
            http.post().uri(webhookUrl)
                    .body(Map.of("text", text))
                    .retrieve().toBodilessEntity();
        } catch (Exception e) {
            log.warn("슬랙 알림 전송 실패 (본 작업에는 영향 없음): {}", e.toString());
        }
    }
}
