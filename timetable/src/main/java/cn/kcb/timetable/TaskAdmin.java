package cn.kcb.timetable;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("mysql")
@RequestMapping("/api/admin/tasks")
public class TaskAdmin {
    private final CurrentUser users;
    private final JdbcClient db;
    public TaskAdmin(CurrentUser users,JdbcClient db){this.users=users;this.db=db;}
    @GetMapping List<Map<String,Object>> tasks(@RequestHeader("Authorization")String auth,@RequestParam(defaultValue="")String state,
                                             @RequestParam(defaultValue="0")int offset){
        users.admin(auth);
        return db.sql("SELECT id,owner,term_id,format,state,error,version,inserted FROM timetable_import WHERE (?='' OR state=?) ORDER BY id LIMIT 100 OFFSET ?")
                .params(state,state,Math.max(offset,0)).query().listOfRows();
    }
    @PostMapping("/{id}/retry")
    @Transactional
    public void retry(@RequestHeader("Authorization")String auth,@PathVariable String id){
        long admin=users.admin(auth);
        if(db.sql("UPDATE timetable_import SET state='queued',error=NULL,dispatched=NULL,version=version+1 WHERE id=? AND state='failed'")
                .param(id).update()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"任务状态已变化");
        db.sql("INSERT INTO task_audit(operator_id,task_id,old_state,new_state) VALUES(?,?,'failed','queued')").params(admin,id).update();
    }
}
