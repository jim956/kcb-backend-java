package cn.kcb.auth.config;

import cn.kcb.auth.entity.LoginGuardConfigEntity;
import cn.kcb.auth.mapper.LoginGuardConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * 首次启动时把环境变量中的默认风控参数写入可管理配置表；已有配置不被覆盖。
 */
@Component
@RequiredArgsConstructor
public class LoginGuardBootstrap implements CommandLineRunner {
    private final LoginGuardConfigMapper configs;
    @Value("${kcb.login-limit:5}")
    private final int maxFailures;
    @Value("${kcb.login-window-seconds:300}")
    private final int windowSeconds;

    @Override
    public void run(String... args) {
        if (configs.current() != null) {
            return;
        }
        LoginGuardConfigEntity row = new LoginGuardConfigEntity();
        row.setId(1);
        row.setMaxFailures(maxFailures);
        row.setWindowSeconds(windowSeconds);
        row.setVersion(1L);
        try {
            configs.insert(row);
        } catch (DuplicateKeyException ignored) {
            // 多实例同时启动时以先写入的配置为准
        }
    }
}