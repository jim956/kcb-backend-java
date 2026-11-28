package cn.kcb.file.controller;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.file.dto.FilePolicy;
import cn.kcb.file.dto.StoredFile;
import cn.kcb.file.entity.PrivateFile;
import cn.kcb.file.service.FileService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class FileController {
    private final AuthClient auth;
    private final FileService files;

    public FileController(AuthClient auth, FileService files) {
        this.auth = auth;
        this.files = files;
    }

    @GetMapping("/upload-policies/{purpose}")
    public FilePolicy policy(@RequestHeader("Authorization") String authorization,
                             @PathVariable String purpose) {
        auth.me(authorization);
        return files.policy(purpose);
    }

    @GetMapping("/files")
    public List<StoredFile> list(@RequestHeader("Authorization") String authorization) {
        return files.list(auth.me(authorization).id());
    }

    @PostMapping("/files")
    public StoredFile upload(@RequestHeader("Authorization") String authorization,
                             @RequestParam String purpose,
                             @RequestParam String name,
                             @RequestParam MultipartFile file) throws IOException {
        return files.store(auth.me(authorization).id(), purpose, name, file);
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<Resource> read(@RequestHeader("Authorization") String authorization,
                                         @PathVariable String id) {
        PrivateFile item = files.find(auth.me(authorization).id(), id);
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentLength(item.getBytes())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", ContentDisposition.attachment()
                        .filename(item.getName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(item.getMediaType()))
                .body(new FileSystemResource(files.path(item)));
    }
}