package cn.kcb.auth.config;

import cn.kcb.auth.mapper.AccountMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {
    private final AccountMapper accounts;
    private final BCryptPasswordEncoder encoder;
    private final String bootstrap;

    public AdminBootstrap(AccountMapper accounts, BCryptPasswordEncoder encoder,
                          @Value("${KCB_ADMIN_PASSWORD:}") String bootstrap) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.bootstrap = bootstrap;
    }

    @Override
    public void run(String... args) {
        if (!bootstrap.isBlank()) {
            accounts.bootstrapAdmin(encoder.encode(bootstrap));
        }
    }
}