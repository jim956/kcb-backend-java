package cn.kcb.auth.controller;

import cn.kcb.auth.dto.LoginRequest;
import cn.kcb.auth.dto.ProfileResponse;
import cn.kcb.auth.dto.RefreshRequest;
import cn.kcb.auth.dto.TokensResponse;
import cn.kcb.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/auth/login")
    public TokensResponse login(@RequestBody LoginRequest body, HttpServletRequest request) {
        return service.login(body.login(), body.password(), request.getRemoteAddr());
    }

    @PostMapping("/auth/refresh")
    public TokensResponse refresh(@RequestBody RefreshRequest body) {
        return service.refresh(body.refreshToken());
    }

    @PostMapping("/auth/logout")
    public void logout(@RequestBody RefreshRequest body) {
        service.logout(body.refreshToken());
    }

    @GetMapping("/me")
    public ProfileResponse me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.me(authorization);
    }
}