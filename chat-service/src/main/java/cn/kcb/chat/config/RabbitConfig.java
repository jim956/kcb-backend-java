package cn.kcb.chat.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitConfig {
    public static final String NOTICE_QUEUE = "kcb.notice";
    public static final String SOCIAL_QUEUE = "kcb.social";

    @Bean
    public Queue noticeQueue() {
        return new Queue(NOTICE_QUEUE, true);
    }

    @Bean
    public Queue socialQueue() {
        return new Queue(SOCIAL_QUEUE, true);
    }
}