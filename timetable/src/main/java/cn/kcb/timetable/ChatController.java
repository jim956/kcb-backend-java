package cn.kcb.timetable;

import java.util.*;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import com.mongodb.client.model.*;
import static com.mongodb.client.model.Filters.*;

@RestController
@Profile("mysql")
@RequestMapping("/api")
public class ChatController {
    record Cursor(long seq){}
    private final Chat chat;
    private final CurrentUser users;
    public ChatController(Chat chat,CurrentUser users){this.chat=chat;this.users=users;}
    @GetMapping("/conversations") List<String> conversations(@RequestHeader("Authorization") String auth){return chat.visible(users.id(auth));}
    @GetMapping("/conversations/{id}/messages") List<Chat.Message> list(@RequestHeader("Authorization") String auth,@PathVariable String id,
              @RequestParam(defaultValue="0") long after,@RequestParam(defaultValue="50") int limit){return chat.page(users.id(auth),id,after,limit);}
    @PostMapping("/conversations/{id}/messages") Chat.Message send(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Chat.Send send){return chat.send(users.id(auth),id,send);}
    @PutMapping("/conversations/{id}/read-cursor") Cursor read(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Cursor cursor){return new Cursor(chat.read(users.id(auth),id,cursor.seq()));}
    @GetMapping("/notifications") Map<String,Object> notices(@RequestHeader("Authorization") String auth){
        long owner=users.id(auth);
        var collection=chat.collection("notices");
        List<Document> list=collection.find(eq("owner",owner)).sort(Sorts.descending("time")).limit(100).into(new ArrayList<>());
        return Map.of("unread",collection.countDocuments(and(eq("owner",owner),eq("read",false))),"items",list);
    }
    @PutMapping("/notifications/{id}/read") void seen(@RequestHeader("Authorization") String auth,@PathVariable String id){
        chat.collection("notices").updateOne(and(eq("_id",id),eq("owner",users.id(auth))),Updates.set("read",true));
    }
}
