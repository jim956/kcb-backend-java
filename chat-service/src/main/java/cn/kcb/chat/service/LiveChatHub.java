package cn.kcb.chat.service;

import org.springframework.web.socket.WebSocketSession;

public interface LiveChatHub {
    void subscribe(WebSocketSession session, long owner);

    void remove(WebSocketSession session);

    boolean subscribed(WebSocketSession session);

    void push(long owner);
}