package cn.kcb.chat.controller;

import cn.kcb.chat.entity.ChatCursor;
import cn.kcb.chat.entity.ChatMessage;
import cn.kcb.chat.entity.SendMessage;
import cn.kcb.chat.service.ChatService;
import cn.kcb.chat.service.CurrentUserService;
import cn.kcb.chat.service.NoticeService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ChatController {
    private final ChatService chat;
    private final NoticeService notices;
    private final CurrentUserService users;

    public ChatController(ChatService chat, NoticeService notices, CurrentUserService users) {
        this.chat = chat;
        this.notices = notices;
        this.users = users;
    }

    @GetMapping("/conversations")
    public List<String> conversations(@RequestHeader("Authorization") String authorization) {
        return chat.visible(users.id(authorization));
    }

    @GetMapping("/conversations/{id}/messages")
    public List<ChatMessage> list(@RequestHeader("Authorization") String authorization,
                                  @PathVariable String id,
                                  @RequestParam(defaultValue = "0") long after,
                                  @RequestParam(defaultValue = "50") int limit) {
        return chat.page(users.id(authorization), id, after, limit);
    }

    @PostMapping("/conversations/{id}/messages")
    public ChatMessage send(@RequestHeader("Authorization") String authorization,
                            @PathVariable String id,
                            @RequestBody SendMessage message) {
        return chat.send(users.id(authorization), id, message);
    }

    @PutMapping("/conversations/{id}/read-cursor")
    public ChatCursor read(@RequestHeader("Authorization") String authorization,
                           @PathVariable String id,
                           @RequestBody ChatCursor cursor) {
        return new ChatCursor(chat.read(users.id(authorization), id, cursor.seq()));
    }

    @GetMapping("/notifications")
    public Map<String, Object> notifications(@RequestHeader("Authorization") String authorization) {
        return notices.notifications(users.id(authorization));
    }

    @PutMapping("/notifications/{id}/read")
    public void seen(@RequestHeader("Authorization") String authorization,
                     @PathVariable String id) {
        notices.markRead(users.id(authorization), id);
    }
}