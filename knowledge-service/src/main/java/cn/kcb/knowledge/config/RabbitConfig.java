package cn.kcb.knowledge.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitConfig {
    public static final String KNOWLEDGE_QUEUE = "kcb.knowledge.events";
    public static final String SOURCE_QUEUE = "kcb.sources";

    @Bean
    public Queue knowledgeQueue() {
        return new Queue(KNOWLEDGE_QUEUE, true);
    }

    @Bean
    public Queue sourceQueue() {
        return new Queue(SOURCE_QUEUE, true);
    }
}