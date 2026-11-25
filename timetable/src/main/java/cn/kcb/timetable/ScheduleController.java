package cn.kcb.timetable;

import java.time.LocalDate;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("mysql")
@RequestMapping("/api/me")
public class ScheduleController {
    private final Schedule schedule;
    private final CurrentUser users;
    public ScheduleController(Schedule schedule,CurrentUser users) { this.schedule=schedule; this.users=users; }

    @GetMapping("/terms")
    List<Schedule.Term> terms(@RequestHeader("Authorization") String auth) { return schedule.terms(users.id(auth)); }

    @PostMapping("/terms")
    long create(@RequestHeader("Authorization") String auth,@RequestBody Schedule.NewTerm term) {
        return schedule.create(users.id(auth),term);
    }

    @GetMapping("/timetable")
    Schedule.Week week(@RequestHeader("Authorization") String auth,@RequestParam(required=false) Long termId,
                       @RequestParam(required=false) LocalDate weekOf) {
        long owner=users.id(auth);
        if (termId==null) termId=schedule.terms(owner).stream().filter(t->weekOf==null || Schedule.inside(t,weekOf))
                .findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"尚未建立该学期课表")).id();
        return schedule.week(owner,termId,weekOf);
    }
    @GetMapping("/terms/{id}/rules")
    List<Schedule.Rule> rules(@RequestHeader("Authorization") String auth,@PathVariable long id) {
        schedule.term(users.id(auth),id,false);
        return schedule.rules(id);
    }
    @PostMapping("/terms/{id}/rules")
    void save(@RequestHeader("Authorization") String auth,@PathVariable long id,@RequestParam long version,
              @RequestBody Schedule.Rule rule) { schedule.save(users.id(auth),id,version,rule); }

    @DeleteMapping("/terms/{id}/rules/{rule}")
    void delete(@RequestHeader("Authorization") String auth,@PathVariable long id,@PathVariable long rule,@RequestParam long version) {
        schedule.remove(users.id(auth),id,version,rule);
    }

    @GetMapping("/terms/{id}/rules/{rule}/exceptions")
    List<Schedule.Change> changes(@RequestHeader("Authorization")String auth,@PathVariable long id,@PathVariable long rule){
        return schedule.changes(users.id(auth),id,rule);
    }
    @DeleteMapping("/terms/{id}/rules/{rule}/exceptions/{date}")
    void restore(@RequestHeader("Authorization")String auth,@PathVariable long id,@PathVariable long rule,
                 @PathVariable LocalDate date,@RequestParam long version){
        schedule.restore(users.id(auth),id,version,rule,date);
    }

    @PutMapping("/terms/{id}/rules/{rule}/exception")
    void exception(@RequestHeader("Authorization") String auth,@PathVariable long id,@PathVariable long rule,
                   @RequestParam long version,@RequestBody Schedule.Change change) {
        schedule.change(users.id(auth),id,version,rule,change);
    }
}
