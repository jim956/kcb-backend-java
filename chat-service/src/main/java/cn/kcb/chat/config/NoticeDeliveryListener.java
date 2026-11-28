package cn.kcb.chat.config;

import cn.kcb.chat.service.LiveChatHub;
import cn.kcb.chat.service.NoticeService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class NoticeDeliveryListener {
    private final NoticeService notices;
    private final LiveChatHub hub;

    public NoticeDeliveryListener(NoticeService notices, LiveChatHub hub) {
        this.notices = notices;
        this.hub = hub;
    }

    @RabbitListener(queues = RabbitConfig.NOTICE_QUEUE)
    public void deliver(String id) {
        var notice = notices.find(id);
        if (notice == null) {
            return;
        }
        hub.push(notice.getLong("owner"));
        notices.delivered(id);
    }
}