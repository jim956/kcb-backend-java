package cn.kcb.auth.config;

import cn.kcb.auth.mapper.AccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminBootstrap implements CommandLineRunner {
    private final AccountMapper accounts;
    private final BCryptPasswordEncoder encoder;
    @Value("${KCB_ADMIN_PASSWORD:}")
    private final String bootstrap;

    @Override
    public void run(String... args) {
        if (!bootstrap.isBlank()) {
            accounts.bootstrapAdmin(encoder.encode(bootstrap));
        }
    }
}