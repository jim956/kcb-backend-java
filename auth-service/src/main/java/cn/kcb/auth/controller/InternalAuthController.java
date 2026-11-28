package cn.kcb.auth.controller;

import cn.kcb.auth.service.AuthService;
import cn.kcb.common.api.AuthUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/auth")
public class InternalAuthController {
    private final AuthService service;

    public InternalAuthController(AuthService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public AuthUser me(@RequestHeader("Authorization") String authorization) {
        return service.user(authorization);
    }
}