package cn.kcb.chat.service;

import java.util.Map;
import org.bson.Document;

public interface NoticeService {
    Map<String, Object> notifications(long owner);

    void markRead(long owner, String id);

    Document find(String id);

    void social(String id, long recipient, String kind, String source, String time);

    void delivered(String id);
}