package cn.kcb.timetable;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@Profile("mysql")
@RequestMapping("/api/ai")
public class AssistantController {
    record Title(String title){}
    record Anchor(String room,String message){}
    private final Assistant ai;private final CurrentUser users;
    public AssistantController(Assistant ai,CurrentUser users){this.ai=ai;this.users=users;}
    @GetMapping("/rooms") List<Assistant.Room> rooms(@RequestHeader("Authorization")String auth){return ai.rooms(users.id(auth));}
    @PostMapping("/rooms") Assistant.Branch create(@RequestHeader("Authorization")String auth,@RequestBody Title t){return ai.room(users.id(auth),t.title());}
    @GetMapping("/rooms/{id}/branches") List<Assistant.Branch> branches(@RequestHeader("Authorization")String auth,@PathVariable String id){return ai.branches(users.id(auth),id);}
    @PostMapping("/branches") Assistant.Branch branch(@RequestHeader("Authorization")String auth,@RequestBody Anchor a){return ai.branch(users.id(auth),a.room(),a.message());}
    @GetMapping("/branches/{id}/messages") List<Assistant.History> history(@RequestHeader("Authorization")String auth,@PathVariable String id){return ai.history(users.id(auth),id);}
    @GetMapping("/messages/{id}/sources")
    List<Assistant.Reference> references(@RequestHeader("Authorization")String auth,@PathVariable String id)throws Exception{
        return ai.references(users.id(auth),id);
    }
    @GetMapping("/messages/{id}/sources/{domain}/{index}")
    Assistant.Evidence source(@RequestHeader("Authorization")String auth,@PathVariable String id,@PathVariable String domain,@PathVariable int index)throws Exception{
        return ai.resolve(users.id(auth),id,domain,index);
    }
    @PostMapping("/runs") Map<String,String> start(@RequestHeader("Authorization")String auth,@RequestBody Assistant.Start s){return Map.of("runId",ai.start(users.id(auth),auth,s));}
    @GetMapping("/runs/{id}") Assistant.Run run(@RequestHeader("Authorization")String auth,@PathVariable String id){return ai.run(users.id(auth),id);}
    @GetMapping(value="/runs/{id}/events",produces="text/event-stream;charset=UTF-8")
    StreamingResponseBody events(@RequestHeader("Authorization")String auth,@PathVariable String id,@RequestParam(defaultValue="0")long after,
                                @RequestHeader(name="Last-Event-ID",defaultValue="0")long last){
        long owner=users.id(auth);ai.run(owner,id);
        return output->{
            long cursor=Math.max(after,last),until=System.currentTimeMillis()+20000;
            while(System.currentTimeMillis()<until){
                var run=ai.run(owner,id);
                var events=ai.events(id,cursor);
                for(var e:events){
                    var frame="id: "+e.seq()+"\ndata: {\"type\":\""+e.type()+"\",\"time\":\""+e.time()+"\",\"body\":"+e.body()+"}\n\n";
                    output.write(frame.getBytes(StandardCharsets.UTF_8));output.flush();cursor=e.seq();
                }
                if(!run.state().equals("running") && events.size()<100){
                    output.write("data: {\"type\":\"snapshot\"}\n\n".getBytes(StandardCharsets.UTF_8));output.flush();return;
                }
                if(events.isEmpty())try{Thread.sleep(300);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}
            }
        };
    }
}
