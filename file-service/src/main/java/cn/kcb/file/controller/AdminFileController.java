package cn.kcb.file.controller;

import cn.kcb.common.web.AdminGuard;
import cn.kcb.common.web.Csv;
import cn.kcb.file.dto.IdBatch;
import cn.kcb.file.entity.PrivateFile;
import cn.kcb.file.service.AdminFileService;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/files")
@RequiredArgsConstructor
public class AdminFileController {
    private final AdminGuard guard;
    private final AdminFileService files;

    @GetMapping
    public List<Map<String, Object>> list(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(required = false) Long owner,
                                          @RequestParam(defaultValue = "") String purpose,
                                          @RequestParam(defaultValue = "") String query,
                                          @RequestParam(defaultValue = "0") int offset,
                                          @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return files.files(owner, purpose, query, offset, limit);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization,
                                         @RequestParam(required = false) Long owner,
                                         @RequestParam(defaultValue = "") String purpose,
                                         @RequestParam(defaultValue = "") String query) {
        guard.require(authorization);
        List<List<Object>> rows = files.export(owner, purpose, query).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("purpose"),
                        row.get("name"), row.get("bytes"), row.get("media_type"),
                        row.get("created_at")))
                .toList();
        return Csv.export("files.csv", List.of("id", "owner", "purpose", "name", "bytes",
                "media_type", "created_at"), rows);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats(@RequestHeader("Authorization") String authorization,
                                     @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        return files.stats(owner);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@RequestHeader("Authorization") String authorization,
                                      @PathVariable String id) {
        guard.require(authorization);
        return files.detail(id);
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> content(@RequestHeader("Authorization") String authorization,
                                            @PathVariable String id) {
        guard.require(authorization);
        PrivateFile item = files.file(id);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentLength(item.getBytes())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", ContentDisposition.attachment()
                        .filename(item.getName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(item.getMediaType()))
                .body(new FileSystemResource(files.path(item)));
    }

    @DeleteMapping("/{id}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable String id) {
        guard.require(authorization);
        files.delete(id);
    }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestHeader("Authorization") String authorization,
                                           @RequestBody IdBatch body) {
        guard.require(authorization);
        return files.batchDelete(body == null ? null : body.ids());
    }
}