package cn.kcb.file.controller;

import cn.kcb.common.api.AuthUser;
import cn.kcb.common.feign.AuthClient;
import cn.kcb.common.web.Csv;
import cn.kcb.file.dto.PolicyUpdate;
import cn.kcb.file.service.PolicyService;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
public class PolicyAdminController {
    private final AuthClient auth;
    private final PolicyService policies;

    @GetMapping("/policies")
    public List<Map<String, Object>> list(@RequestHeader("Authorization") String authorization) {
        admin(authorization);
        return policies.list();
    }

    @PutMapping("/policies/{purpose}")
    public void update(@RequestHeader("Authorization") String authorization,
                       @PathVariable String purpose,
                       @RequestBody PolicyUpdate body) {
        AuthUser user = admin(authorization);
        policies.update(user.id(), purpose, body.maxBytes(), body.version());
    }

    @GetMapping("/policy-audit")
    public List<Map<String, Object>> audit(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(defaultValue = "0") int offset) {
        admin(authorization);
        return policies.audit(offset);
    }

    @GetMapping("/policy-audit/export")
    public ResponseEntity<byte[]> exportAudit(
            @RequestHeader("Authorization") String authorization) {
        admin(authorization);
        List<List<Object>> rows = policies.auditExport().stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("operator_id"),
                        row.get("purpose"), row.get("old_value"), row.get("new_value"),
                        row.get("created_at")))
                .toList();
        return Csv.export("policy-audit.csv", List.of("id", "operator_id", "purpose",
                "old_value", "new_value", "created_at"), rows);
    }

    private AuthUser admin(String authorization) {
        AuthUser user = auth.me(authorization);
        if (!user.administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }
}