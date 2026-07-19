package kr.ledger.teller.domain;

/** 소재 큐 상태머신: PENDING → GENERATING → GENERATED → PUBLISHED / REJECTED */
public enum TopicStatus {
    PENDING("대기"),
    GENERATING("생성 중"),
    GENERATED("생성 완료"),
    PUBLISHED("발행됨"),
    REJECTED("탈락");

    private final String label;

    TopicStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
