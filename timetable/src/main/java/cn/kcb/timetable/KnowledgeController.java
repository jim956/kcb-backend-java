package cn.kcb.timetable;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final Knowledge kb;
    private final CurrentUser users;
    public KnowledgeController(Knowledge kb,CurrentUser users){this.kb=kb;this.users=users;}
    @GetMapping List<Knowledge.Doc> list(@RequestHeader("Authorization") String auth){return kb.list(users.id(auth));}
    @PostMapping Map<String,String> create(@RequestHeader("Authorization") String auth,@RequestBody Knowledge.Request r){return Map.of("id",kb.save(users.id(auth),auth,null,r.fileId()));}
    @PutMapping("/{id}") void replace(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Knowledge.Request r){kb.save(users.id(auth),auth,id,r.fileId());}
    @DeleteMapping("/{id}") void delete(@RequestHeader("Authorization") String auth,@PathVariable String id){kb.delete(users.id(auth),id);}
    @PostMapping("/search") List<Knowledge.Citation> find(@RequestHeader("Authorization") String auth,@RequestBody Knowledge.Find f){return kb.find(users.id(auth),f);}
    @GetMapping("/{id}/versions/{version}/chunks/{position}") Knowledge.Segment cite(@RequestHeader("Authorization") String auth,@PathVariable String id,@PathVariable long version,@PathVariable int position){
        return kb.citation(users.id(auth),id,version,position);
    }
}
