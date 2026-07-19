package kr.ledger.teller.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;
import kr.ledger.teller.config.TellerProps;
import org.springframework.stereotype.Service;

/**
 * 이미지 파일 저장소 — DB엔 경로만, 파일은 로컬 폴더에.
 * 저장 루트(teller.storage-root) 아래 게시물별 폴더({날짜}_{주제})를 자동 생성한다.
 */
@Service
public class StorageService {

    /** 허용 파일명: slide_01.png 형식만 (경로 조작 방지) */
    private static final Pattern SLIDE_NAME = Pattern.compile("slide_\\d{2}\\.png");

    private final Path root;

    public StorageService(TellerProps props) {
        this.root = Path.of(props.storageRoot()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("저장 루트 생성 실패: " + root, e);
        }
    }

    /** base64 이미지들을 게시물 폴더에 저장하고 폴더 절대경로를 반환. */
    public Path storeImages(String topicTitle, List<ImageFile> images) {
        Path dir = root.resolve(LocalDate.now() + "_" + slug(topicTitle));
        try {
            Files.createDirectories(dir);
            for (ImageFile img : images) {
                String name = safeName(img.filename());
                Files.write(dir.resolve(name), Base64.getDecoder().decode(img.data()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 저장 실패: " + dir, e);
        }
        return dir;
    }

    /** 게시물 폴더에서 슬라이드 파일 경로를 안전하게 해석 (traversal 방지). */
    public Path resolveSlide(String storageDir, String filename) {
        if (!SLIDE_NAME.matcher(filename).matches()) {
            throw new IllegalArgumentException("잘못된 파일명: " + filename);
        }
        return Path.of(storageDir).resolve(filename).normalize();
    }

    private String safeName(String filename) {
        String name = Path.of(filename).getFileName().toString();
        if (!SLIDE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("허용되지 않는 파일명: " + filename);
        }
        return name;
    }

    /** 파이썬 build.py의 _slug와 동일 규칙 — 한글·영숫자 외 문자를 _로 */
    private String slug(String s) {
        return s.replaceAll("[^0-9A-Za-z가-힣]+", "_").replaceAll("^_+|_+$", "");
    }

    public record ImageFile(String filename, String data) {}
}
