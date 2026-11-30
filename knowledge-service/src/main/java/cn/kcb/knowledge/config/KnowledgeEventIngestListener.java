package cn.kcb.knowledge.config;

import cn.kcb.knowledge.service.KnowledgeEventService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KnowledgeEventIngestListener {
    public record Message(String id, String doc, long version, boolean deleted) {
    }

    private final KnowledgeEventService events;
    private final ObjectMapper json;

    @RabbitListener(queues = RabbitConfig.KNOWLEDGE_QUEUE)
    public void receive(String payload) throws Exception {
        Message message = json.readValue(payload, Message.class);
        events.ingest(message.id(), message.doc(), message.version(), message.deleted());
    }
}