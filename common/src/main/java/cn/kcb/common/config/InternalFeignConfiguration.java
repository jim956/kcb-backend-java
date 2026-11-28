package cn.kcb.common.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 所有内部 Feign 调用统一携带内网调用键，接收方由 InternalKeyFilter 校验。
 */
@Configuration(proxyBeanMethods = false)
public class InternalFeignConfiguration {
    @Bean
    public RequestInterceptor internalKeyInterceptor(@Value("${kcb.internal-key:}") String key) {
        return template -> {
            if (!key.isBlank()) {
                template.header("X-Internal-Key", key);
            }
        };
    }
}