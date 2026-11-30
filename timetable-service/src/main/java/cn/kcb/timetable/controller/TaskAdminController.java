package cn.kcb.timetable.controller;

import cn.kcb.common.web.Csv;
import cn.kcb.timetable.dto.TaskBatch;
import cn.kcb.timetable.service.CurrentUserService;
import cn.kcb.timetable.service.ImportService;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/tasks")
@RequiredArgsConstructor
public class TaskAdminController {
    private final CurrentUserService users;
    private final ImportService imports;

    @GetMapping
    public List<Map<String, Object>> tasks(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(defaultValue = "") String state,
                                           @RequestParam(defaultValue = "0") int offset) {
        users.admin(authorization);
        return imports.tasks(state, offset);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization,
                                         @RequestParam(defaultValue = "") String state) {
        users.admin(authorization);
        List<List<Object>> rows = imports.exportTasks(state).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("term_id"),
                        row.get("format"), row.get("state"), row.get("error"),
                        row.get("version"), row.get("inserted"), row.get("dispatched")))
                .toList();
        return Csv.export("import-tasks.csv", List.of("id", "owner", "term_id", "format",
                "state", "error", "version", "inserted", "dispatched"), rows);
    }

    @PostMapping("/{id}/retry")
    public void retry(@RequestHeader("Authorization") String authorization,
                      @PathVariable String id) {
        long admin = users.admin(authorization);
        imports.retry(admin, id);
    }

    @PostMapping("/batch-retry")
    public Map<String, Object> retryBatch(@RequestHeader("Authorization") String authorization,
                                          @RequestBody TaskBatch body) {
        long admin = users.admin(authorization);
        return imports.retryBatch(admin, body == null ? null : body.ids());
    }
}