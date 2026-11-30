package cn.kcb.chat.controller;

import cn.kcb.chat.dto.IdBatch;
import cn.kcb.chat.dto.MessageBatch;
import cn.kcb.chat.service.AdminChatService;
import cn.kcb.common.web.AdminGuard;
import cn.kcb.common.web.Csv;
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
@RequestMapping("/api/admin/chat")
@RequiredArgsConstructor
public class AdminChatController {
    private final AdminGuard guard;
    private final AdminChatService chat;

    @GetMapping("/stats")
    public Map<String, Object> stats(@RequestHeader("Authorization") String authorization) {
        guard.require(authorization);
        return chat.stats();
    }

    @GetMapping("/archives")
    public List<Map<String, Object>> archives(@RequestHeader("Authorization") String authorization,
                                              @RequestParam(required = false) Long owner,
                                              @RequestParam(defaultValue = "") String state,
                                              @RequestParam(defaultValue = "") String query,
                                              @RequestParam(defaultValue = "0") int offset,
                                              @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return chat.archives(owner, state, query, offset, limit);
    }

    @GetMapping("/archives/export")
    public ResponseEntity<byte[]> exportArchives(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(required = false) Long owner,
            @RequestParam(defaultValue = "") String state) {
        guard.require(authorization);
        List<List<Object>> rows = chat.exportArchives(owner, state).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("state"),
                        row.get("fileId")))
                .toList();
        return Csv.export("chat-archives.csv",
                List.of("id", "owner", "state", "fileId"), rows);
    }

    @GetMapping("/archives/{id}")
    public Map<String, Object> archive(@RequestHeader("Authorization") String authorization,
                                       @PathVariable String id) {
        guard.require(authorization);
        return chat.archive(id);
    }

    @GetMapping("/archives/{id}/rows")
    public List<Map<String, Object>> rows(@RequestHeader("Authorization") String authorization,
                                          @PathVariable String id,
                                          @RequestParam(defaultValue = "0") int offset,
                                          @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return chat.archiveRows(id, offset, limit);
    }

    @GetMapping("/archives/{id}/rows/export")
    public ResponseEntity<byte[]> exportRows(@RequestHeader("Authorization") String authorization,
                                             @PathVariable String id) {
        guard.require(authorization);
        List<List<Object>> rows = chat.exportArchiveRows(id).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("archive"), row.get("owner"),
                        row.get("seq"), row.get("sender"), row.get("rawSender"),
                        row.get("rawTime"), row.get("text"), row.get("time"), row.get("indexed")))
                .toList();
        return Csv.export("archive-rows.csv", List.of("id", "archive", "owner", "seq", "sender",
                "rawSender", "rawTime", "text", "time", "indexed"), rows);
    }

    @DeleteMapping("/archives/{id}")
    public void deleteArchive(@RequestHeader("Authorization") String authorization,
                              @PathVariable String id) {
        guard.require(authorization);
        chat.deleteArchive(id);
    }

    @PostMapping("/archives/batch-delete")
    public Map<String, Object> batchDeleteArchives(
            @RequestHeader("Authorization") String authorization,
            @RequestBody IdBatch body) {
        guard.require(authorization);
        return chat.batchDeleteArchives(body == null ? null : body.ids());
    }

    @GetMapping("/conversations")
    public List<Map<String, Object>> conversations(
            @RequestHeader("Authorization") String authorization,
            @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return chat.conversations(limit);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<Map<String, Object>> messages(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String id,
            @RequestParam(defaultValue = "0") long after,
            @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return chat.messages(id, after, limit);
    }

    @GetMapping("/conversations/{id}/messages/export")
    public ResponseEntity<byte[]> exportMessages(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String id) {
        guard.require(authorization);
        List<List<Object>> rows = chat.exportMessages(id).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("conversation"),
                        row.get("seq"), row.get("sender"), row.get("text"), row.get("time"),
                        row.get("quote"), row.get("summary"), row.get("deleted")))
                .toList();
        return Csv.export("chat-messages.csv", List.of("id", "conversation", "seq", "sender",
                "text", "time", "quote", "summary", "deleted"), rows);
    }

    @DeleteMapping("/conversations/{id}/messages/{seq}")
    public void deleteMessage(@RequestHeader("Authorization") String authorization,
                              @PathVariable String id,
                              @PathVariable long seq) {
        guard.require(authorization);
        chat.deleteMessage(id, seq);
    }

    @PostMapping("/conversations/{id}/messages/batch-delete")
    public Map<String, Object> batchDeleteMessages(
            @RequestHeader("Authorization") String authorization,
            @PathVariable String id,
            @RequestBody MessageBatch body) {
        guard.require(authorization);
        return chat.batchDeleteMessages(id, body == null ? null : body.seqs());
    }
}