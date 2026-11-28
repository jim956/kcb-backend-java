package cn.kcb.chat.service;

import cn.kcb.chat.entity.ChatMessage;
import cn.kcb.chat.entity.SendMessage;
import java.util.List;

public interface ChatService {
    List<String> visible(long owner);

    List<Long> members(long viewer, String conversation);

    void check(long viewer, String conversation);

    ChatMessage send(long viewer, String conversation, SendMessage message);

    List<ChatMessage> page(long owner, String conversation, long after, int limit);

    long read(long owner, String conversation, long seq);
}