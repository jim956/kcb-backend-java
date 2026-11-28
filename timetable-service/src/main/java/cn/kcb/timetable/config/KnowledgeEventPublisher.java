package cn.kcb.timetable.config;

import cn.kcb.timetable.entity.KnowledgeEventOutboxEntity;
import cn.kcb.timetable.mapper.KnowledgeEventOutboxMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeEventPublisher {
    public record Message(String id, String doc, long version, boolean deleted) {
    }

    private final KnowledgeEventOutboxMapper events;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    public KnowledgeEventPublisher(KnowledgeEventOutboxMapper events, RabbitTemplate rabbit,
                                    ObjectMapper json) {
        this.events = events;
        this.rabbit = rabbit;
        this.json = json;
    }

    @Scheduled(fixedDelay = 5000)
    public void publish() throws Exception {
        for (KnowledgeEventOutboxEntity event : events.unpublished(100)) {
            rabbit.convertAndSend(RabbitConfig.KNOWLEDGE_QUEUE,
                    json.writeValueAsString(new Message(event.getId(), event.getDoc(),
                            event.getVersion(), Boolean.TRUE.equals(event.getDeleted()))));
            events.published(event.getId());
        }
    }
}