package cn.kcb.auth.config;

import cn.kcb.auth.mapper.AccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoAccounts implements CommandLineRunner {
    private final AccountMapper accounts;
    private final BCryptPasswordEncoder encoder;
    @Value("${KCB_DEMO_PASSWORD}")
    private final String password;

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