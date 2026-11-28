package cn.kcb.auth.config;

import cn.kcb.auth.mapper.AccountMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
public class DemoAccounts implements CommandLineRunner {
    private final AccountMapper accounts;
    private final BCryptPasswordEncoder encoder;
    private final String password;

    public DemoAccounts(AccountMapper accounts, BCryptPasswordEncoder encoder,
                        @Value("${KCB_DEMO_PASSWORD}") String password) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (password.isBlank()) {
            throw new IllegalArgumentException("需要设置演示账号密码");
        }
        accounts.seed("jia", "甲", encoder.encode(password));
        accounts.seed("yi", "乙", encoder.encode(password));
        accounts.seed("bing", "丙", encoder.encode(password));
    }
}