package cn.kcb.auth.controller;

import cn.kcb.auth.mapper.LoginAuditMapper;
import cn.kcb.auth.service.AuthService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AuthService auth;
    private final LoginAuditMapper audits;

    public AdminController(AuthService auth, LoginAuditMapper audits) {
        this.auth = auth;
        this.audits = audits;
    }

    @GetMapping("/login-audit")
    public List<Map<String, Object>> risk(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(defaultValue = "0") int offset) {
        if (!auth.me(authorization).administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return audits.page(Math.max(0, offset));
    }
}