package cn.kcb.assistant.controller;

import cn.kcb.assistant.dto.IdBatch;
import cn.kcb.assistant.service.AdminAssistantService;
import cn.kcb.common.web.AdminGuard;
import cn.kcb.common.web.Csv;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/admin/ai")
@RequiredArgsConstructor
public class AdminAssistantController {
    private final AdminGuard guard;
    private final AdminAssistantService assistant;

    @GetMapping("/rooms")
    public List<Map<String, Object>> rooms(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(required = false) Long owner,
                                           @RequestParam(defaultValue = "") String query,
                                           @RequestParam(defaultValue = "0") int offset,
                                           @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return assistant.rooms(owner, query, offset, limit);
    }

    @GetMapping("/rooms/export")
    public ResponseEntity<byte[]> exportRooms(@RequestHeader("Authorization") String authorization,
                                              @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        List<List<Object>> rows = assistant.exportRooms(owner).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("title"),
                        row.get("created")))
                .toList();
        return Csv.export("ai-rooms.csv", List.of("id", "owner", "title", "created"), rows);
    }

    @GetMapping("/rooms/{id}")
    public Map<String, Object> room(@RequestHeader("Authorization") String authorization,
                                    @PathVariable String id) {
        guard.require(authorization);
        return assistant.room(id);
    }

    @GetMapping("/rooms/{id}/messages")
    public List<Map<String, Object>> messages(@RequestHeader("Authorization") String authorization,
                                              @PathVariable String id,
                                              @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return assistant.messages(id, limit);
    }

    @GetMapping("/rooms/{id}/branches")
    public List<Map<String, Object>> branches(@RequestHeader("Authorization") String authorization,
                                              @PathVariable String id) {
        guard.require(authorization);
        return assistant.branches(id);
    }

    @DeleteMapping("/rooms/{id}")
    public void deleteRoom(@RequestHeader("Authorization") String authorization,
                           @PathVariable String id) {
        guard.require(authorization);
        assistant.deleteRoom(id);
    }

    @PostMapping("/rooms/batch-delete")
    public Map<String, Object> batchDeleteRooms(
            @RequestHeader("Authorization") String authorization,
            @RequestBody IdBatch body) {
        guard.require(authorization);
        return assistant.batchDeleteRooms(body == null ? null : body.ids());
    }

    @GetMapping("/runs")
    public List<Map<String, Object>> runs(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(required = false) Long owner,
                                          @RequestParam(defaultValue = "") String state,
                                          @RequestParam(defaultValue = "0") int offset,
                                          @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return assistant.runs(owner, state, offset, limit);
    }

    @GetMapping("/runs/export")
    public ResponseEntity<byte[]> exportRuns(@RequestHeader("Authorization") String authorization,
                                             @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        List<List<Object>> rows = assistant.exportRuns(owner).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("branch"), row.get("owner"),
                        row.get("state"), row.get("question"), row.get("answer"),
                        row.get("error"), row.get("created"), row.get("updated")))
                .toList();
        return Csv.export("ai-runs.csv", List.of("id", "branch", "owner", "state", "question",
                "answer", "error", "created", "updated"), rows);
    }

    @PostMapping("/runs/{id}/cancel")
    public void cancelRun(@RequestHeader("Authorization") String authorization,
                          @PathVariable String id) {
        guard.require(authorization);
        assistant.cancelRun(id);
    }

    @GetMapping("/usage")
    public List<Map<String, Object>> usage(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(required = false) Long owner,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                           LocalDate day,
                                           @RequestParam(defaultValue = "0") int offset,
                                           @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return assistant.usage(owner, day, offset, limit);
    }

    @GetMapping("/usage/summary")
    public Map<String, Object> usageSummary(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        return assistant.usageSummary(owner);
    }

    @GetMapping("/usage/export")
    public ResponseEntity<byte[]> exportUsage(@RequestHeader("Authorization") String authorization,
                                              @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        List<List<Object>> rows = assistant.exportUsage(owner).stream()
                .map(row -> Arrays.asList(row.get("owner"), row.get("day"), row.get("runs")))
                .toList();
        return Csv.export("ai-usage.csv", List.of("owner", "day", "runs"), rows);
    }
}