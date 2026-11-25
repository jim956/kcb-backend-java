package cn.kcb.timetable;

import java.util.*;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
@RequestMapping("/api")
public class ArchiveController {
    record FileId(String fileId){}
    private final Archives archives;
    private final MessageSearch search;
    private final CurrentUser users;
    public ArchiveController(Archives archives,MessageSearch search,CurrentUser users){this.archives=archives;this.search=search;this.users=users;}
    @GetMapping("/archives") List<Document> list(@RequestHeader("Authorization") String auth){return archives.list(users.id(auth));}
    @PostMapping("/archives") Archives.Preview open(@RequestHeader("Authorization") String auth,@RequestBody FileId file)throws Exception{
        return archives.open(users.id(auth),auth,file.fileId());
    }
    @PostMapping("/archives/{id}/preview") Archives.Preview parse(@RequestHeader("Authorization") String auth,@PathVariable String id,
            @RequestParam(defaultValue="false") boolean confirm,@RequestBody Archives.Mapping m)throws Exception{
        return archives.parse(users.id(auth),id,m,confirm);
    }
    @DeleteMapping("/archives/{id}") void delete(@RequestHeader("Authorization") String auth,@PathVariable String id){archives.delete(users.id(auth),id);}
    @PostMapping("/message-search") List<MessageSearch.Hit> find(@RequestHeader("Authorization") String auth,@RequestBody MessageSearch.Filter f){return search.search(users.id(auth),f);}
    @GetMapping("/message-search/context") List<MessageSearch.Hit> context(@RequestHeader("Authorization") String auth,@RequestParam String source,@RequestParam String scope,@RequestParam long seq){
        return search.context(users.id(auth),source,scope,seq);
    }
}
