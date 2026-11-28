package cn.kcb.chat.config;

import cn.kcb.chat.service.CurrentUserService;
import cn.kcb.chat.service.LiveChatHub;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class LiveChatHandler extends TextWebSocketHandler {
    private final CurrentUserService users;
    private final LiveChatHub hub;

    public LiveChatHandler(CurrentUserService users, LiveChatHub hub) {
        this.users = users;
        this.hub = hub;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if (hub.subscribed(session)) {
            return;
        }
        try {
            long owner = users.id("Bearer " + message.getPayload());
            hub.subscribe(session, owner);
            session.sendMessage(new TextMessage("ready"));
        } catch (Exception e) {
            session.close(CloseStatus.POLICY_VIOLATION);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.remove(session);
    }
}