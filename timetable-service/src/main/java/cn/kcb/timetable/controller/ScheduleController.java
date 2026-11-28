package cn.kcb.timetable.controller;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.Rule;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.Week;
import cn.kcb.timetable.service.CurrentUserService;
import cn.kcb.timetable.service.ScheduleService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/me")
public class ScheduleController {
    private final ScheduleService schedule;
    private final CurrentUserService users;

    public ScheduleController(ScheduleService schedule, CurrentUserService users) {
        this.schedule = schedule;
        this.users = users;
    }

    @GetMapping("/terms")
    public List<Term> terms(@RequestHeader("Authorization") String authorization) {
        return schedule.terms(users.id(authorization));
    }

    @PostMapping("/terms")
    public long create(@RequestHeader("Authorization") String authorization,
                       @RequestBody NewTerm term) {
        return schedule.create(users.id(authorization), term);
    }

    @GetMapping("/timetable")
    public Week week(@RequestHeader("Authorization") String authorization,
                     @RequestParam(required = false) Long termId,
                     @RequestParam(required = false)
                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekOf) {
        long owner = users.id(authorization);
        if (termId == null) {
            termId = schedule.terms(owner).stream()
                    .filter(t -> weekOf == null || schedule.inside(t, weekOf))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "尚未建立该学期课表"))
                    .id();
        }
        return schedule.week(owner, termId, weekOf);
    }

    @GetMapping("/terms/{id}/rules")
    public List<Rule> rules(@RequestHeader("Authorization") String authorization,
                            @PathVariable long id) {
        schedule.term(users.id(authorization), id, false);
        return schedule.rules(id);
    }

    @PostMapping("/terms/{id}/rules")
    public void save(@RequestHeader("Authorization") String authorization,
                     @PathVariable long id,
                     @RequestParam long version,
                     @RequestBody Rule rule) {
        schedule.save(users.id(authorization), id, version, rule);
    }

    @DeleteMapping("/terms/{id}/rules/{rule}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id,
                       @PathVariable long rule,
                       @RequestParam long version) {
        schedule.remove(users.id(authorization), id, version, rule);
    }

    @GetMapping("/terms/{id}/rules/{rule}/exceptions")
    public List<Change> changes(@RequestHeader("Authorization") String authorization,
                                @PathVariable long id,
                                @PathVariable long rule) {
        return schedule.changes(users.id(authorization), id, rule);
    }

    @DeleteMapping("/terms/{id}/rules/{rule}/exceptions/{date}")
    public void restore(@RequestHeader("Authorization") String authorization,
                        @PathVariable long id,
                        @PathVariable long rule,
                        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        @RequestParam long version) {
        schedule.restore(users.id(authorization), id, version, rule, date);
    }

    @PutMapping("/terms/{id}/rules/{rule}/exception")
    public void exception(@RequestHeader("Authorization") String authorization,
                          @PathVariable long id,
                          @PathVariable long rule,
                          @RequestParam long version,
                          @RequestBody Change change) {
        schedule.change(users.id(authorization), id, version, rule, change);
    }
}