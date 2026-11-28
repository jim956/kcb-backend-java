package cn.kcb.timetable.controller;

import cn.kcb.timetable.service.CurrentUserService;
import cn.kcb.timetable.service.ImportService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/tasks")
public class TaskAdminController {
    private final CurrentUserService users;
    private final ImportService imports;

    public TaskAdminController(CurrentUserService users, ImportService imports) {
        this.users = users;
        this.imports = imports;
    }

    @GetMapping
    public List<Map<String, Object>> tasks(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(defaultValue = "") String state,
                                           @RequestParam(defaultValue = "0") int offset) {
        users.admin(authorization);
        return imports.tasks(state, offset);
    }

    @PostMapping("/{id}/retry")
    public void retry(@RequestHeader("Authorization") String authorization,
                      @PathVariable String id) {
        long admin = users.admin(authorization);
        imports.retry(admin, id);
    }
}