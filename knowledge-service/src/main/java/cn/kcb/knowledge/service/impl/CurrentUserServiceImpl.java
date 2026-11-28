package cn.kcb.knowledge.service.impl;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.knowledge.service.CurrentUserService;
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