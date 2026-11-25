package cn.kcb.identity;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
public class DemoAccounts implements CommandLineRunner {
    private final Accounts accounts;
    private final BCryptPasswordEncoder encoder;
    private final String password;

    public DemoAccounts(Accounts accounts, BCryptPasswordEncoder encoder,
                        @Value("${KCB_DEMO_PASSWORD}") String password) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.password = password;
    }

    public void run(String... args) {
        if (password.isBlank()) throw new IllegalArgumentException("需要设置演示账号密码");
        accounts.seed("jia","甲",encoder.encode(password));
        accounts.seed("yi","乙",encoder.encode(password));
        accounts.seed("bing","丙",encoder.encode(password));
    }
}
