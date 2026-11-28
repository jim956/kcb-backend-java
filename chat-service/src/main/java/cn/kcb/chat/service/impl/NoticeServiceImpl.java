package cn.kcb.chat.service.impl;

import cn.kcb.chat.mapper.NoticeMapper;
import cn.kcb.chat.service.NoticeService;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;

@Service
public class NoticeServiceImpl implements NoticeService {
    private final NoticeMapper notices;
    private final RabbitTemplate rabbit;

    public NoticeServiceImpl(NoticeMapper notices, RabbitTemplate rabbit) {
        this.notices = notices;
        this.rabbit = rabbit;
    }

    @Override
    public Map<String, Object> notifications(long owner) {
        notices.indexes();
        var collection = notices.notices();
        List<Document> items = collection.find(eq("owner", owner))
                .sort(Sorts.descending("time")).limit(100).into(new ArrayList<>());
        long unread = collection.countDocuments(and(eq("owner", owner), eq("read", false)));
        return Map.of("unread", unread, "items", items);
    }

    @Override
    public void markRead(long owner, String id) {
        notices.notices().updateOne(and(eq("_id", id), eq("owner", owner)), set("read", true));
    }

    @Override
    public Document find(String id) {
        return notices.notices().find(eq("_id", id)).first();
    }

    @Override
    public void social(String id, long recipient, String kind, String source, String time) {
        notices.indexes();
        var notice = new Document("_id", id)
                .append("owner", recipient)
                .append("kind", kind)
                .append("source", source)
                .append("time", time)
                .append("pending", true)
                .append("read", false);
        notices.notices().updateOne(eq("_id", id),
                new Document("$setOnInsert", notice),
                new com.mongodb.client.model.UpdateOptions().upsert(true));
    }

    @Override
    public void delivered(String id) {
        notices.notices().updateOne(eq("_id", id), combine(set("pending", false)));
    }

    @Scheduled(fixedDelay = 2500)
    public void publishPending() {
        for (Document notice : notices.notices().find(eq("pending", true)).limit(100)) {
            rabbit.convertAndSend(cn.kcb.chat.config.RabbitConfig.NOTICE_QUEUE,
                    notice.getString("_id"));
        }
    }
}