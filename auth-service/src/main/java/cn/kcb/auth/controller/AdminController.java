package cn.kcb.auth.controller;

import cn.kcb.auth.mapper.LoginAuditMapper;
import cn.kcb.auth.service.AuthService;
import cn.kcb.common.web.Csv;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AuthService auth;
    private final LoginAuditMapper audits;

    @GetMapping("/login-audit")
    public List<Map<String, Object>> risk(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(defaultValue = "0") int offset) {
        if (!auth.me(authorization).administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return audits.page(Math.max(0, offset));
    }

    @GetMapping("/login-audit/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization) {
        if (!auth.me(authorization).administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要管理员账号");
        }
        List<List<Object>> rows = audits.exportAll().stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("login"), row.get("source"),
                        row.get("result"), row.get("created_at")))
                .toList();
        return Csv.export("login-audit.csv",
                List.of("id", "login", "source", "result", "created_at"), rows);
    }
}