package kr.ledger.teller.domain;

/** 게시물 상태. mint 결과(generated/needs_review/failed) + 사람이 발행 처리(PUBLISHED). */
public enum PostStatus {
    GENERATED("생성 완료"),
    NEEDS_REVIEW("검수 필요"),
    FAILED("실패"),
    PUBLISHED("발행됨");

    private final String label;

    PostStatus(String label) { this.label = label; }

    public String getLabel() { return label; }

    /** mint 콜백의 status 문자열 → enum (모르는 값은 FAILED). */
    public static PostStatus fromMint(String s) {
        if (s == null) return FAILED;
        return switch (s) {
            case "generated" -> GENERATED;
            case "needs_review" -> NEEDS_REVIEW;
            default -> FAILED;
        };
    }
}
