package cn.kcb.auth.controller;

import cn.kcb.auth.service.AuthService;
import cn.kcb.common.api.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/auth")
@RequiredArgsConstructor
public class InternalAuthController {
    private final AuthService service;

    @GetMapping("/me")
    public AuthUser me(@RequestHeader("Authorization") String authorization) {
        return service.user(authorization);
    }
}