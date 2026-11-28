package cn.kcb.timetable.controller;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.Friend;
import cn.kcb.common.api.Group;
import cn.kcb.common.api.MatchResult;
import cn.kcb.common.api.Shared;
import cn.kcb.timetable.dto.GrantRequest;
import cn.kcb.timetable.dto.GroupName;
import cn.kcb.timetable.dto.OverlayRequest;
import cn.kcb.timetable.service.CurrentUserService;
import cn.kcb.timetable.service.SharingService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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

@RestController
@RequestMapping("/api")
public class SharingController {
    private final SharingService sharing;
    private final CurrentUserService users;

    public SharingController(SharingService sharing, CurrentUserService users) {
        this.sharing = sharing;
        this.users = users;
    }

    @GetMapping("/friends")
    public List<Friend> friends(@RequestHeader("Authorization") String authorization) {
        return sharing.friends(users.id(authorization));
    }

    @PostMapping("/friends/{target}")
    public void friend(@RequestHeader("Authorization") String authorization,
                       @PathVariable long target,
                       @RequestParam(defaultValue = "false") boolean accept) {
        sharing.friend(users.id(authorization), target, accept);
    }

    @GetMapping("/groups")
    public List<Group> groups(@RequestHeader("Authorization") String authorization) {
        return sharing.groups(users.id(authorization));
    }

    @PostMapping("/groups")
    public long group(@RequestHeader("Authorization") String authorization,
                      @RequestBody GroupName body) {
        return sharing.group(users.id(authorization), body.name());
    }

    @GetMapping("/groups/{id}/members")
    public List<Long> members(@RequestHeader("Authorization") String authorization,
                              @PathVariable long id) {
        return sharing.members(users.id(authorization), id);
    }

    @PostMapping("/groups/{id}/invite/{target}")
    public void invite(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id,
                       @PathVariable long target) {
        sharing.invite(users.id(authorization), id, target);
    }

    @PostMapping("/groups/{id}/join")
    public void join(@RequestHeader("Authorization") String authorization,
                     @PathVariable long id) {
        sharing.join(users.id(authorization), id);
    }

    @DeleteMapping("/groups/{id}/membership")
    public void leave(@RequestHeader("Authorization") String authorization,
                      @PathVariable long id) {
        sharing.leave(users.id(authorization), id);
    }

    @PutMapping("/timetable-grants")
    public void grant(@RequestHeader("Authorization") String authorization,
                      @RequestBody GrantRequest body) {
        sharing.grant(users.id(authorization), body.audience(), body.target(), body.level());
    }

    @PutMapping("/me/terms/{id}/empty-week")
    public void empty(@RequestHeader("Authorization") String authorization,
                      @PathVariable long id,
                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        sharing.empty(users.id(authorization), id, date);
    }

    @GetMapping("/shared-timetables/{owner}")
    public Shared week(@RequestHeader("Authorization") String authorization,
                       @PathVariable long owner,
                       @RequestParam(required = false) Long groupId,
                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return sharing.week(users.id(authorization), owner, groupId, date);
    }

    @PostMapping("/shared-timetables")
    public List<Shared> overlay(@RequestHeader("Authorization") String authorization,
                                @RequestBody OverlayRequest body) {
        return sharing.overlay(users.id(authorization), body.members(), body.groupId(), body.date());
    }

    @PostMapping("/availability/matches")
    public MatchResult match(@RequestHeader("Authorization") String authorization,
                             @RequestBody AvailabilityMatch match) {
        return sharing.match(users.id(authorization), match);
    }
}