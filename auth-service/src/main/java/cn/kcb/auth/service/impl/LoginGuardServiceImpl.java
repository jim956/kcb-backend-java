package cn.kcb.auth.service.impl;

import cn.kcb.auth.entity.LoginGuardConfigEntity;
import cn.kcb.auth.mapper.LoginAuditMapper;
import cn.kcb.auth.mapper.LoginGuardConfigMapper;
import cn.kcb.auth.service.LoginGuardService;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class LoginGuardServiceImpl implements LoginGuardService {
    private static final DefaultRedisScript<Long> WAIT = new DefaultRedisScript<>("""
            local wait = 0
            for _,k in ipairs(KEYS) do
              if tonumber(redis.call('GET', k) or 0) >= tonumber(ARGV[1]) then
                wait = math.max(wait, redis.call('TTL', k), 1)
              end
            end
            return wait
            """, Long.class);
    private static final DefaultRedisScript<Long> FAIL = new DefaultRedisScript<>("""
            for _,k in ipairs(KEYS) do
              if redis.call('INCR',k)==1 then redis.call('EXPIRE',k,ARGV[1]) end
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final LoginAuditMapper audits;
    private final LoginGuardConfigMapper configs;
    @Value("${kcb.login-limit}")
    private final int limit;
    @Value("${kcb.login-window-seconds}")
    private final int window;

    private int[] settings() {
        LoginGuardConfigEntity config = configs.current();
        return config == null
                ? new int[]{limit, window}
                : new int[]{config.getMaxFailures(), config.getWindowSeconds()};
    }

    private List<String> keys(String login, String source) {
        String encoded = Base64.getUrlEncoder().encodeToString(login.getBytes(StandardCharsets.UTF_8));
        return List.of("login:account:" + encoded, "login:source:" + source);
    }

    @Override
    public void check(String login, String source) {
        Long wait = redis.execute(WAIT, keys(login, source),
                Integer.toString(settings()[0]));
        if (wait != null && wait > 0) {
            audits.audit(login, source, "restricted");
            throw new SlowDown(wait);
        }
    }

    @Override
    public void failed(String login, String source) {
        redis.execute(FAIL, keys(login, source), Integer.toString(settings()[1]));
        audits.audit(login, source, "bad_credentials");
        check(login, source);
    }

    static class SlowDown extends ResponseStatusException {
        private final long wait;

        SlowDown(long wait) {
            super(HttpStatus.TOO_MANY_REQUESTS, "请在 " + wait + " 秒后重试");
            this.wait = wait;
        }

        @Override
        public HttpHeaders getHeaders() {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.RETRY_AFTER, Long.toString(wait));
            return headers;
        }
    }
}