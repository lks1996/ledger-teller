package kr.ledger.teller.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** teller.* 설정 바인딩. 값 주입은 application.yml → 환경변수 순. */
@ConfigurationProperties(prefix = "teller")
public record TellerProps(
        String storageRoot,   // 이미지 저장 루트
        String ingestToken,   // mint 콜백 검증 토큰 (빈 값이면 검증 생략)
        String handle,        // 인스타 계정 핸들 (프로필 헤더 표시용)
        Security security
) {
    public record Security(boolean enabled, String username, String password) {}
}
