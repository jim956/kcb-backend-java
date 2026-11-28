package cn.kcb.timetable.config;

import cn.kcb.timetable.entity.SocialEventEntity;
import cn.kcb.timetable.mapper.SocialEventMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SocialEventPublisher {
    public record Message(String id, long recipient, String kind, String source) {
    }

    private final SocialEventMapper events;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    public SocialEventPublisher(SocialEventMapper events, RabbitTemplate rabbit, ObjectMapper json) {
        this.events = events;
        this.rabbit = rabbit;
        this.json = json;
    }

    @Scheduled(fixedDelay = 2500)
    public void publish() throws Exception {
        for (SocialEventEntity event : events.undelivered(50)) {
            rabbit.convertAndSend(RabbitConfig.SOCIAL_QUEUE,
                    json.writeValueAsString(new Message(event.getId(), event.getRecipient(),
                            event.getKind(), event.getSource())));
            events.delivered(event.getId());
        }
    }
}