package cn.kcb.chat.service.impl;

import cn.kcb.chat.service.LiveChatHub;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@Service
public class LiveChatHubImpl implements LiveChatHub {
    private final Map<WebSocketSession, Long> subscribers = new ConcurrentHashMap<>();

    @Override
    public void subscribe(WebSocketSession session, long owner) {
        subscribers.put(session, owner);
    }

    @Override
    public void remove(WebSocketSession session) {
        subscribers.remove(session);
    }

    @Override
    public boolean subscribed(WebSocketSession session) {
        return subscribers.containsKey(session);
    }

    @Override
    public void push(long owner) {
        for (var entry : subscribers.entrySet()) {
            if (!entry.getValue().equals(owner)) {
                continue;
            }
            WebSocketSession session = entry.getKey();
            try {
                synchronized (session) {
                    if (session.isOpen()) {
                        session.sendMessage(new TextMessage("changed"));
                    }
                }
            } catch (Exception e) {
                subscribers.remove(session);
            }
        }
    }
}