package cn.kcb.knowledge.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class XxlJobConfig {
    @Bean
    @ConditionalOnProperty(name = "kcb.xxl-admin")
    public XxlJobSpringExecutor executor(@Value("${kcb.xxl-admin}") String admin,
                                         @Value("${KCB_XXL_TOKEN:}") String token) {
        var executor = new XxlJobSpringExecutor();
        executor.setAdminAddresses(admin);
        executor.setAccessToken(token);
        executor.setAppname("kcb-projections");
        return executor;
    }
}