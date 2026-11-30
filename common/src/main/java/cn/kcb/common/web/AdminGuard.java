package cn.kcb.common.web;

import cn.kcb.common.api.AuthUser;
import cn.kcb.common.feign.AuthClient;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 管理端接口统一鉴权：调用 auth-service 校验当前令牌，并要求账号具有管理员身份。
 * auth-service 自身不注册 AuthClient，因此这里用 ObjectProvider 延迟取用。
 */
@Component
@RequiredArgsConstructor
public class AdminGuard {
    private final ObjectProvider<AuthClient> auth;

    public AuthUser require(String authorization) {
        AuthClient client = auth.getIfAvailable();
        if (client == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "管理端鉴权未配置");
        }
        AuthUser user = client.me(authorization);
        if (!user.administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要管理员账号");
        }
        return user;
    }

    public long requireId(String authorization) {
        return require(authorization).id();
    }
}