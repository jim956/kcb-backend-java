package cn.kcb.timetable;

import com.mongodb.client.model.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.Instant;
import org.bson.Document;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

@Configuration
@Profile("mysql")
@EnableWebSocket
public class LiveChat extends TextWebSocketHandler implements WebSocketConfigurer {
    private final cn.kcb.platform.Platform platform;
    private final CurrentUser users;
    private final Chat chat;
    private final JdbcClient db;
    private final RabbitTemplate rabbit;
    private final Map<WebSocketSession,Long> subscribers=new ConcurrentHashMap<>();
    public LiveChat(CurrentUser users,Chat chat,JdbcClient db,RabbitTemplate rabbit,cn.kcb.platform.Platform platform){this.platform=platform;this.users=users;this.chat=chat;this.db=db;this.rabbit=rabbit;}
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry){
        registry.addHandler(this,"/api/chat/live").setAllowedOriginPatterns(platform.origins());
    }
    @Override protected void handleTextMessage(WebSocketSession session,TextMessage message)throws Exception{
        if(subscribers.containsKey(session))return;
        try{subscribers.put(session,users.id("Bearer "+message.getPayload()));session.sendMessage(new TextMessage("ready"));}
        catch(Exception e){session.close(CloseStatus.POLICY_VIOLATION);}
    }
    @Override public void afterConnectionClosed(WebSocketSession s,CloseStatus status){subscribers.remove(s);}
    @Bean Queue noticeQueue(){return new Queue("kcb.notice",true);}
    @Scheduled(fixedDelay=2500)
    void dispatch(){
        record Event(String id,long recipient,String kind,String source){}
        for(var e:db.sql("SELECT id,recipient,kind,source FROM social_event WHERE delivered=FALSE LIMIT 50").query(Event.class).list()){
            var notice=new Document("_id",e.id()+":"+e.recipient()).append("owner",e.recipient()).append("kind",e.kind())
                    .append("source",e.source()).append("time",Instant.now().toString()).append("pending",true).append("read",false);
            chat.collection("notices").updateOne(eq("_id",notice.get("_id")),new Document("$setOnInsert",notice),new UpdateOptions().upsert(true));
            db.sql("UPDATE social_event SET delivered=TRUE WHERE id=?").param(e.id()).update();
        }
        for(var n:chat.collection("notices").find(eq("pending",true)).limit(100)){
            // 消费者确认通知后清除 pending，投递或处理失败可重投。
            rabbit.convertAndSend("kcb.notice",n.getString("_id"));
        }
    }
    @RabbitListener(queues="kcb.notice")
    void deliver(String id){
        var n=chat.collection("notices").find(eq("_id",id)).first();
        if(n==null)return;
        for(var entry:subscribers.entrySet()) if(entry.getValue().equals(n.getLong("owner"))){
            var session=entry.getKey();
            try{synchronized(session){if(session.isOpen())session.sendMessage(new TextMessage("changed"));}}
            catch(Exception e){subscribers.remove(session);}
        }
        chat.collection("notices").updateOne(eq("_id",id),set("pending",false));
    }
}
