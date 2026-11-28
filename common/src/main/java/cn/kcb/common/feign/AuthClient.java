package cn.kcb.common.feign;

import cn.kcb.common.api.AuthUser;
import cn.kcb.common.config.InternalFeignConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "kcb-auth", path = "/internal/auth", contextId = "authClient",
        configuration = InternalFeignConfiguration.class)
public interface AuthClient {
    @GetMapping("/me")
    AuthUser me(@RequestHeader("Authorization") String authorization);
}