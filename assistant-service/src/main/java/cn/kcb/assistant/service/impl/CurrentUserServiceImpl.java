package cn.kcb.assistant.service.impl;

import cn.kcb.assistant.service.CurrentUserService;
import cn.kcb.common.feign.AuthClient;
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