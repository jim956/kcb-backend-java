package cn.kcb.timetable.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitConfig {
    public static final String IMPORT_QUEUE = "timetable.import";
    public static final String SOCIAL_QUEUE = "kcb.social";
    public static final String KNOWLEDGE_QUEUE = "kcb.knowledge.events";

    @Bean
    public Queue timetableImportQueue() {
        return new Queue(IMPORT_QUEUE, true);
    }

    @Bean
    public Queue socialQueue() {
        return new Queue(SOCIAL_QUEUE, true);
    }

    @Bean
    public Queue knowledgeQueue() {
        return new Queue(KNOWLEDGE_QUEUE, true);
    }
}