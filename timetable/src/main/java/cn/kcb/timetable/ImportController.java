package cn.kcb.timetable;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
@RequestMapping("/api/timetable-imports")
public class ImportController {
    private final Imports imports;
    private final CurrentUser users;
    public ImportController(Imports imports,CurrentUser users){this.imports=imports;this.users=users;}
    @PostMapping Map<String,String> create(@RequestHeader("Authorization") String auth,@RequestBody Imports.Create c){
        return Map.of("id",imports.create(users.id(auth),auth,c));
    }
    @GetMapping List<String> history(@RequestHeader("Authorization") String auth){return imports.history(users.id(auth));}
    @GetMapping("/{id}") Imports.Preview read(@RequestHeader("Authorization") String auth,@PathVariable String id){
        return imports.preview(users.id(auth),id);
    }
    @PutMapping("/{id}") void edit(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Imports.Edit edit){
        imports.edit(users.id(auth),id,edit);
    }
    @PostMapping("/{id}/confirm") Imports.Preview confirm(@RequestHeader("Authorization") String auth,@PathVariable String id,@RequestBody Imports.Confirm c){
        return imports.confirm(users.id(auth),id,c);
    }
    @PostMapping("/{id}/retry") void retry(@RequestHeader("Authorization") String auth,@PathVariable String id){imports.transition(users.id(auth),id,false);}
    @DeleteMapping("/{id}") void cancel(@RequestHeader("Authorization") String auth,@PathVariable String id){imports.transition(users.id(auth),id,true);}
}
