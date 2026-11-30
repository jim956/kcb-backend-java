package cn.kcb.auth.service;

import cn.kcb.auth.dto.AccountBatch;
import cn.kcb.auth.dto.AccountCreate;
import cn.kcb.auth.dto.AccountUpdate;
import cn.kcb.auth.dto.LoginGuardUpdate;
import java.util.List;
import java.util.Map;

public interface AdminAccountService {
    List<Map<String, Object>> accounts(String query, Boolean disabled, Boolean administrator,
                                       int offset, int limit);

    Map<String, Object> account(long id);

    long create(long operator, AccountCreate body);

    void update(long operator, long id, AccountUpdate body);

    void resetPassword(long operator, long id, String password);

    List<Map<String, Object>> sessions(long id);

    void revokeSessions(long operator, long id);

    Map<String, Object> batch(long operator, AccountBatch body);

    List<Map<String, Object>> export(String query, Boolean disabled, Boolean administrator);

    List<Map<String, Object>> audits(int offset, int limit);

    List<Map<String, Object>> exportAudits();

    Map<String, Object> loginGuard();

    void updateLoginGuard(long operator, LoginGuardUpdate body);
}