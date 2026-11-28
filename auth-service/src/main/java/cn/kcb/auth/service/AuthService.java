package cn.kcb.auth.service;

import cn.kcb.auth.dto.ProfileResponse;
import cn.kcb.auth.dto.TokensResponse;
import cn.kcb.common.api.AuthUser;

public interface AuthService {
    TokensResponse login(String name, String password, String source);

    TokensResponse refresh(String refresh);

    void logout(String refresh);

    long owner(String authorization);

    ProfileResponse me(String authorization);

    AuthUser user(String authorization);
}