package cn.kcb.auth.service.impl;

import cn.kcb.auth.dto.AccountBatch;
import cn.kcb.auth.dto.AccountCreate;
import cn.kcb.auth.dto.AccountUpdate;
import cn.kcb.auth.dto.LoginGuardUpdate;
import cn.kcb.auth.entity.Account;
import cn.kcb.auth.entity.LoginGuardConfigEntity;
import cn.kcb.auth.mapper.AccountMapper;
import cn.kcb.auth.mapper.AdminAuditMapper;
import cn.kcb.auth.mapper.LoginGuardConfigMapper;
import cn.kcb.auth.mapper.LoginSessionMapper;
import cn.kcb.auth.service.AdminAccountService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminAccountServiceImpl implements AdminAccountService {
    private static final int MAX_PAGE = 500;
    private final AccountMapper accounts;
    private final LoginSessionMapper sessions;
    private final LoginGuardConfigMapper guards;
    private final AdminAuditMapper audits;
    private final BCryptPasswordEncoder encoder;
    private final ObjectMapper json;
    @Value("${kcb.login-limit:5}")
    private final int fallbackFailures;
    @Value("${kcb.login-window-seconds:300}")
    private final int fallbackWindow;

    @Override
    public List<Map<String, Object>> accounts(String query, Boolean disabled, Boolean administrator,
                                              int offset, int limit) {
        return accounts.page(query, disabled, administrator, Math.max(0, offset), page(limit));
    }

    @Override
    public Map<String, Object> account(long id) {
        return view(required(id));
    }

    @Override
    @Transactional
    public long create(long operator, AccountCreate body) {
        if (body == null) {
            throw bad("请填写账号信息");
        }
        String login = body.login() == null ? "" : body.login().strip().toLowerCase(Locale.ROOT);
        if (!login.matches("[a-z0-9][a-z0-9._-]{2,63}")) {
            throw bad("账号需为 3–64 位小写字母、数字或 ._-");
        }
        String name = name(body.displayName());
        String password = password(body.password());
        if (accounts.byLogin(login) != null) {
            throw conflict("账号已存在");
        }
        Account account = new Account();
        account.setLogin(login);
        account.setDisplayName(name);
        account.setPasswordHash(encoder.encode(password));
        account.setAdministrator(body.administrator());
        account.setDisabled(false);
        try {
            accounts.insert(account);
        } catch (DuplicateKeyException e) {
            throw conflict("账号已存在");
        }
        long id = account.getId();
        audit(operator, "account.create", Long.toString(id),
                Map.of("login", login, "administrator", body.administrator()));
        return id;
    }

    @Override
    @Transactional
    public void update(long operator, long id, AccountUpdate body) {
        if (body == null) {
            throw bad("请填写修改内容");
        }
        Account target = required(id);
        Map<String, Object> changes = new LinkedHashMap<>();
        if (body.displayName() != null) {
            String name = name(body.displayName());
            if (!name.equals(target.getDisplayName())) {
                accounts.setDisplayName(id, name);
                changes.put("displayName", name);
            }
        }
        if (body.administrator() != null
                && !body.administrator().equals(target.getAdministrator())) {
            boolean grant = body.administrator();
            if (!grant) {
                guardSelfAdmin(operator, target, "不能取消自己的管理员身份");
                guardLastAdmin(target, "至少保留一名可用管理员");
            }
            accounts.setAdministrator(id, grant);
            changes.put("administrator", grant);
        }
        if (body.disabled() != null && !body.disabled().equals(target.getDisabled())) {
            boolean disabled = body.disabled();
            if (disabled) {
                if (target.getId() == operator) {
                    throw bad("不能停用自己的账号");
                }
                guardLastAdmin(target, "至少保留一名可用管理员");
                sessions.revokeOwner(id);
            }
            accounts.setDisabled(id, disabled);
            changes.put("disabled", disabled);
        }
        if (!changes.isEmpty()) {
            audit(operator, "account.update", Long.toString(id), changes);
        }
    }

    @Override
    @Transactional
    public void resetPassword(long operator, long id, String password) {
        required(id);
        accounts.setPassword(id, encoder.encode(password(password)));
        sessions.revokeOwner(id);
        audit(operator, "account.password", Long.toString(id), Map.of("sessionsRevoked", true));
    }

    @Override
    public List<Map<String, Object>> sessions(long id) {
        required(id);
        return sessions.listByOwner(id);
    }

    @Override
    @Transactional
    public void revokeSessions(long operator, long id) {
        required(id);
        int count = sessions.revokeOwner(id);
        audit(operator, "account.sessions.revoke", Long.toString(id), Map.of("count", count));
    }

    @Override
    @Transactional
    public Map<String, Object> batch(long operator, AccountBatch body) {
        if (body == null || body.ids() == null || body.ids().isEmpty()) {
            throw bad("请选择账号");
        }
        if (body.ids().size() > 200) {
            throw bad("单次最多操作 200 个账号");
        }
        String action = body.action() == null ? "" : body.action().strip().toLowerCase(Locale.ROOT);
        if (!List.of("disable", "enable", "grant", "revoke").contains(action)) {
            throw bad("未知批量操作");
        }
        List<Long> applied = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (Long id : body.ids()) {
            Account target = id == null ? null : accounts.byId(id);
            if (target == null) {
                skipped.add(skip(id, "账号不存在"));
                continue;
            }
            try {
                switch (action) {
                    case "disable" -> {
                        if (target.getId() == operator) {
                            throw bad("不能停用自己");
                        }
                        if (Boolean.TRUE.equals(target.getDisabled())) {
                            skipped.add(skip(id, "已是停用状态"));
                            continue;
                        }
                        guardLastAdmin(target, "至少保留一名可用管理员");
                        accounts.setDisabled(id, true);
                        sessions.revokeOwner(id);
                    }
                    case "enable" -> {
                        if (!Boolean.TRUE.equals(target.getDisabled())) {
                            skipped.add(skip(id, "已是可用状态"));
                            continue;
                        }
                        accounts.setDisabled(id, false);
                    }
                    case "grant" -> {
                        if (Boolean.TRUE.equals(target.getAdministrator())) {
                            skipped.add(skip(id, "已是管理员"));
                            continue;
                        }
                        accounts.setAdministrator(id, true);
                    }
                    case "revoke" -> {
                        if (!Boolean.TRUE.equals(target.getAdministrator())) {
                            skipped.add(skip(id, "不是管理员"));
                            continue;
                        }
                        if (target.getId() == operator) {
                            throw bad("不能取消自己的管理员身份");
                        }
                        guardLastAdmin(target, "至少保留一名可用管理员");
                        accounts.setAdministrator(id, false);
                    }
                    default -> throw bad("未知批量操作");
                }
                applied.add(id);
            } catch (ResponseStatusException e) {
                skipped.add(skip(id, e.getReason()));
            }
        }
        Map<String, Object> result = Map.of("applied", applied, "skipped", skipped);
        audit(operator, "account.batch." + action, "", result);
        return result;
    }

    @Override
    public List<Map<String, Object>> export(String query, Boolean disabled, Boolean administrator) {
        return accounts.export(query, disabled, administrator);
    }

    @Override
    public List<Map<String, Object>> audits(int offset, int limit) {
        return audits.page(Math.max(0, offset), page(limit));
    }

    @Override
    public List<Map<String, Object>> exportAudits() {
        return audits.exportAll();
    }

    @Override
    public Map<String, Object> loginGuard() {
        LoginGuardConfigEntity config = guards.current();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("maxFailures", config == null ? fallbackFailures : config.getMaxFailures());
        result.put("windowSeconds", config == null ? fallbackWindow : config.getWindowSeconds());
        result.put("version", config == null ? 0L : config.getVersion());
        result.put("updatedBy", config == null ? null : config.getUpdatedBy());
        result.put("updatedAt", config == null ? null : config.getUpdatedAt());
        return result;
    }

    @Override
    @Transactional
    public void updateLoginGuard(long operator, LoginGuardUpdate body) {
        if (body == null || body.maxFailures() == null || body.windowSeconds() == null
                || body.version() == null) {
            throw bad("请填写失败次数、统计窗口和版本");
        }
        if (body.maxFailures() < 1 || body.maxFailures() > 100) {
            throw bad("失败次数需在 1–100 之间");
        }
        if (body.windowSeconds() < 30 || body.windowSeconds() > 86400) {
            throw bad("统计窗口需在 30–86400 秒之间");
        }
        LoginGuardConfigEntity current = guards.current();
        if (current != null) {
            int changed = guards.update(null, new LambdaUpdateWrapper<LoginGuardConfigEntity>()
                    .eq(LoginGuardConfigEntity::getId, 1)
                    .eq(LoginGuardConfigEntity::getVersion, body.version())
                    .set(LoginGuardConfigEntity::getMaxFailures, body.maxFailures())
                    .set(LoginGuardConfigEntity::getWindowSeconds, body.windowSeconds())
                    .set(LoginGuardConfigEntity::getUpdatedBy, operator)
                    .setSql("version=version+1"));
            if (changed != 1) {
                throw conflict("配置已变更，请刷新");
            }
        } else {
            LoginGuardConfigEntity row = new LoginGuardConfigEntity();
            row.setId(1);
            row.setMaxFailures(body.maxFailures());
            row.setWindowSeconds(body.windowSeconds());
            row.setVersion(1L);
            row.setUpdatedBy(operator);
            guards.insert(row);
        }
        audit(operator, "login-guard.update", "1", Map.of(
                "maxFailures", body.maxFailures(), "windowSeconds", body.windowSeconds()));
    }

    private Account required(long id) {
        Account account = accounts.byId(id);
        if (account == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "账号不存在");
        }
        return account;
    }

    private void guardSelfAdmin(long operator, Account target, String reason) {
        if (target.getId() == operator) {
            throw bad(reason);
        }
    }

    private void guardLastAdmin(Account target, String reason) {
        if (Boolean.TRUE.equals(target.getAdministrator())
                && !Boolean.TRUE.equals(target.getDisabled())
                && accounts.activeAdministrators() <= 1) {
            throw conflict(reason);
        }
    }

    private Map<String, Object> view(Account account) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", account.getId());
        view.put("login", account.getLogin());
        view.put("displayName", account.getDisplayName());
        view.put("administrator", account.getAdministrator());
        view.put("disabled", account.getDisabled());
        view.put("createdAt", account.getCreatedAt());
        return view;
    }

    private static String name(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isEmpty() || name.length() > 80) {
            throw bad("显示名称需为 1–80 个字符");
        }
        return name;
    }

    private static String password(String value) {
        int bytes = value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
        if (bytes < 8 || bytes > 72) {
            throw bad("密码需为 8–72 字节");
        }
        return value;
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }

    private static Map<String, String> skip(Long id, String reason) {
        return Map.of("id", id == null ? "" : Long.toString(id), "reason", reason);
    }

    private void audit(long operator, String action, String target, Object detail) {
        try {
            audits.audit(operator, action, target,
                    detail == null ? null : json.writeValueAsString(detail));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}