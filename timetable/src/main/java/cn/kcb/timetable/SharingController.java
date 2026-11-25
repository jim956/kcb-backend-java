package cn.kcb.timetable;

import java.time.LocalDate;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
@RequestMapping("/api")
public class SharingController {
    record GroupName(String name){}
    record Grant(String audience,long target,String level){}
    private final Sharing sharing;
    private final CurrentUser users;
    public SharingController(Sharing sharing,CurrentUser users){this.sharing=sharing;this.users=users;}
    @GetMapping("/friends") List<Sharing.Friend> friends(@RequestHeader("Authorization") String auth){return sharing.friends(users.id(auth));}
    @PostMapping("/friends/{target}") void friend(@RequestHeader("Authorization") String auth,@PathVariable long target,@RequestParam(defaultValue="false") boolean accept){
        sharing.friend(users.id(auth),target,accept);
    }
    @GetMapping("/groups") List<Sharing.Group> groups(@RequestHeader("Authorization") String auth){return sharing.groups(users.id(auth));}
    @PostMapping("/groups") long group(@RequestHeader("Authorization") String auth,@RequestBody GroupName name){return sharing.group(users.id(auth),name.name());}
    @GetMapping("/groups/{id}/members") List<Long> members(@RequestHeader("Authorization") String auth,@PathVariable long id){return sharing.members(users.id(auth),id);}
    @PostMapping("/groups/{id}/invite/{target}") void invite(@RequestHeader("Authorization") String auth,@PathVariable long id,@PathVariable long target){sharing.invite(users.id(auth),id,target);}
    @PostMapping("/groups/{id}/join") void join(@RequestHeader("Authorization") String auth,@PathVariable long id){sharing.join(users.id(auth),id);}
    @DeleteMapping("/groups/{id}/membership") void leave(@RequestHeader("Authorization") String auth,@PathVariable long id){sharing.leave(users.id(auth),id);}
    @PutMapping("/timetable-grants") void grant(@RequestHeader("Authorization") String auth,@RequestBody Grant g){sharing.grant(users.id(auth),g.audience(),g.target(),g.level());}
    @PutMapping("/me/terms/{id}/empty-week") void empty(@RequestHeader("Authorization") String auth,@PathVariable long id,@RequestParam LocalDate date){
        sharing.empty(users.id(auth),id,date);
    }
    @GetMapping("/shared-timetables/{owner}") Sharing.Shared week(@RequestHeader("Authorization") String auth,@PathVariable long owner,@RequestParam(required=false) Long groupId,@RequestParam LocalDate date){
        return sharing.week(users.id(auth),owner,groupId,date);
    }
    record Overlay(List<Long> members,Long groupId,LocalDate date){}
    @PostMapping("/shared-timetables")
    List<Sharing.Shared> overlay(@RequestHeader("Authorization")String auth,@RequestBody Overlay o){
        return sharing.overlay(users.id(auth),o.members(),o.groupId(),o.date());
    }
    @PostMapping("/availability/matches") Sharing.Result match(@RequestHeader("Authorization") String auth,@RequestBody Sharing.Match m){
        return sharing.match(users.id(auth),m);
    }
}
