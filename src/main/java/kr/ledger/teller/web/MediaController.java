package kr.ledger.teller.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import kr.ledger.teller.repo.PostRepository;
import kr.ledger.teller.service.StorageService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 게시물 슬라이드 이미지 서빙 — 파일시스템에서 직접 (DB 안 탐). */
@RestController
public class MediaController {

    private final PostRepository posts;
    private final StorageService storage;

    public MediaController(PostRepository posts, StorageService storage) {
        this.posts = posts;
        this.storage = storage;
    }

    @GetMapping("/media/{postId}/{filename}")
    public ResponseEntity<FileSystemResource> slide(@PathVariable Long postId,
                                                    @PathVariable String filename) {
        return posts.findById(postId)
                .filter(p -> p.getStorageDir() != null)
                .map(p -> storage.resolveSlide(p.getStorageDir(), filename))
                .filter(Files::isRegularFile)
                .map(this::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<FileSystemResource> ok(Path path) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS))
                .body(new FileSystemResource(path));
    }
}
