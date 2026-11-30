package cn.kcb.knowledge.controller;

import cn.kcb.common.web.AdminGuard;
import cn.kcb.common.web.Csv;
import cn.kcb.knowledge.dto.IdBatch;
import cn.kcb.knowledge.service.AdminKnowledgeService;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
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
@RequestMapping("/api/admin/knowledge")
@RequiredArgsConstructor
public class AdminKnowledgeController {
    private final AdminGuard guard;
    private final AdminKnowledgeService knowledge;

    @GetMapping
    public List<Map<String, Object>> list(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(required = false) Long owner,
                                          @RequestParam(defaultValue = "") String state,
                                          @RequestParam(defaultValue = "") String query,
                                          @RequestParam(defaultValue = "0") int offset,
                                          @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return knowledge.documents(owner, state, query, offset, limit);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization,
                                         @RequestParam(required = false) Long owner,
                                         @RequestParam(defaultValue = "") String state,
                                         @RequestParam(defaultValue = "") String query) {
        guard.require(authorization);
        List<List<Object>> rows = knowledge.export(owner, state, query).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("file_id"),
                        row.get("name"), row.get("version"), row.get("state"),
                        row.get("media_type"), row.get("error")))
                .toList();
        return Csv.export("knowledge.csv", List.of("id", "owner", "file_id", "name", "version",
                "state", "media_type", "error"), rows);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@RequestHeader("Authorization") String authorization,
                                      @PathVariable String id) {
        guard.require(authorization);
        return knowledge.document(id);
    }

    @GetMapping("/{id}/chunks")
    public List<Map<String, Object>> chunks(@RequestHeader("Authorization") String authorization,
                                            @PathVariable String id,
                                            @RequestParam(required = false) Long version,
                                            @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return knowledge.chunks(id, version, limit);
    }

    @PostMapping("/{id}/retry")
    public void retry(@RequestHeader("Authorization") String authorization,
                      @PathVariable String id) {
        guard.require(authorization);
        knowledge.retry(id);
    }

    @DeleteMapping("/{id}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable String id) {
        guard.require(authorization);
        knowledge.delete(id);
    }

    @PostMapping("/batch-delete")
    public Map<String, Object> batchDelete(@RequestHeader("Authorization") String authorization,
                                           @RequestBody IdBatch body) {
        guard.require(authorization);
        return knowledge.batchDelete(body == null ? null : body.ids());
    }
}