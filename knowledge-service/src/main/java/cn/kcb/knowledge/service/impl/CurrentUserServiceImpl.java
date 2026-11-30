package cn.kcb.knowledge.service.impl;

import cn.kcb.common.feign.AuthClient;
import cn.kcb.knowledge.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrentUserServiceImpl implements CurrentUserService {
    private final AuthClient auth;

    @Override
    public long id(String authorization) {
        return auth.me(authorization).id();
    }
}