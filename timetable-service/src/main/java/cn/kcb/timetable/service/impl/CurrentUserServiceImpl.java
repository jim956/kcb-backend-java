package cn.kcb.timetable.service.impl;

import cn.kcb.common.api.AuthUser;
import cn.kcb.common.feign.AuthClient;
import cn.kcb.timetable.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CurrentUserServiceImpl implements CurrentUserService {
    private final AuthClient auth;

    @Override
    public long id(String authorization) {
        return auth.me(authorization).id();
    }

    @Override
    public long admin(String authorization) {
        AuthUser user = auth.me(authorization);
        if (!user.administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user.id();
    }
}