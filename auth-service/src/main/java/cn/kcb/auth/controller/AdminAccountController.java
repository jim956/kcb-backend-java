package cn.kcb.auth.controller;

import cn.kcb.auth.dto.AccountBatch;
import cn.kcb.auth.dto.AccountCreate;
import cn.kcb.auth.dto.AccountUpdate;
import cn.kcb.auth.dto.LoginGuardUpdate;
import cn.kcb.auth.dto.PasswordReset;
import cn.kcb.auth.dto.ProfileResponse;
import cn.kcb.auth.service.AdminAccountService;
import cn.kcb.auth.service.AuthService;
import cn.kcb.common.web.Csv;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAccountController {
    private final AuthService auth;
    private final AdminAccountService accounts;

    @GetMapping("/accounts")
    public List<Map<String, Object>> list(@RequestHeader("Authorization") String authorization,
                                          @RequestParam(defaultValue = "") String query,
                                          @RequestParam(required = false) Boolean disabled,
                                          @RequestParam(required = false) Boolean administrator,
                                          @RequestParam(defaultValue = "0") int offset,
                                          @RequestParam(defaultValue = "100") int limit) {
        admin(authorization);
        return accounts.accounts(query, disabled, administrator, offset, limit);
    }

    @GetMapping("/accounts/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization,
                                         @RequestParam(defaultValue = "") String query,
                                         @RequestParam(required = false) Boolean disabled,
                                         @RequestParam(required = false) Boolean administrator) {
        admin(authorization);
        List<List<Object>> rows = accounts.export(query, disabled, administrator).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("login"),
                        row.get("display_name"), row.get("administrator"),
                        row.get("disabled"), row.get("created_at")))
                .toList();
        return Csv.export("accounts.csv",
                List.of("id", "login", "display_name", "administrator", "disabled", "created_at"),
                rows);
    }

    @GetMapping("/accounts/{id}")
    public Map<String, Object> detail(@RequestHeader("Authorization") String authorization,
                                      @PathVariable long id) {
        admin(authorization);
        return accounts.account(id);
    }

    @PostMapping("/accounts")
    public Map<String, Long> create(@RequestHeader("Authorization") String authorization,
                                    @RequestBody AccountCreate body) {
        long operator = admin(authorization);
        return Map.of("id", accounts.create(operator, body));
    }

    @PatchMapping("/accounts/{id}")
    public void update(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id,
                       @RequestBody AccountUpdate body) {
        accounts.update(admin(authorization), id, body);
    }

    @PostMapping("/accounts/{id}/password")
    public void password(@RequestHeader("Authorization") String authorization,
                         @PathVariable long id,
                         @RequestBody PasswordReset body) {
        accounts.resetPassword(admin(authorization), id,
                body == null ? null : body.password());
    }

    @GetMapping("/accounts/{id}/sessions")
    public List<Map<String, Object>> sessions(@RequestHeader("Authorization") String authorization,
                                              @PathVariable long id) {
        admin(authorization);
        return accounts.sessions(id);
    }

    @DeleteMapping("/accounts/{id}/sessions")
    public void revokeSessions(@RequestHeader("Authorization") String authorization,
                               @PathVariable long id) {
        accounts.revokeSessions(admin(authorization), id);
    }

    @PostMapping("/accounts/batch")
    public Map<String, Object> batch(@RequestHeader("Authorization") String authorization,
                                     @RequestBody AccountBatch body) {
        return accounts.batch(admin(authorization), body);
    }

    @GetMapping("/login-guard")
    public Map<String, Object> loginGuard(@RequestHeader("Authorization") String authorization) {
        admin(authorization);
        return accounts.loginGuard();
    }

    @PutMapping("/login-guard")
    public void loginGuard(@RequestHeader("Authorization") String authorization,
                           @RequestBody LoginGuardUpdate body) {
        accounts.updateLoginGuard(admin(authorization), body);
    }

    @GetMapping("/audit")
    public List<Map<String, Object>> audit(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(defaultValue = "0") int offset,
                                           @RequestParam(defaultValue = "100") int limit) {
        admin(authorization);
        return accounts.audits(offset, limit);
    }

    @GetMapping("/audit/export")
    public ResponseEntity<byte[]> exportAudit(@RequestHeader("Authorization") String authorization) {
        admin(authorization);
        List<List<Object>> rows = accounts.exportAudits().stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("operator_id"),
                        row.get("action"), row.get("target"), row.get("detail"),
                        row.get("created_at")))
                .toList();
        return Csv.export("admin-audit.csv",
                List.of("id", "operator_id", "action", "target", "detail", "created_at"), rows);
    }

    private long admin(String authorization) {
        ProfileResponse user = auth.me(authorization);
        if (!user.administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要管理员账号");
        }
        return user.id();
    }
}