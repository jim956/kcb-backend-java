package cn.kcb.assistant.service.impl;

import cn.kcb.assistant.service.CurrentUserService;
import cn.kcb.common.feign.AuthClient;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserServiceImpl implements CurrentUserService {
    private final AuthClient auth;

    public CurrentUserServiceImpl(AuthClient auth) {
        this.auth = auth;
    }

    @Override
    public long id(String authorization) {
        return auth.me(authorization).id();
    }
}