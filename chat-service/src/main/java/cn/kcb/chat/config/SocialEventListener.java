package cn.kcb.chat.config;

import cn.kcb.chat.service.NoticeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SocialEventListener {
    public record SocialMessage(String id, long recipient, String kind, String source) {
    }

    private final NoticeService notices;
    private final ObjectMapper json;

    @RabbitListener(queues = RabbitConfig.SOCIAL_QUEUE)
    public void receive(String payload) throws Exception {
        SocialMessage message = json.readValue(payload, SocialMessage.class);
        notices.social(message.id(), message.recipient(), message.kind(), message.source(),
                Instant.now().toString());
    }
}