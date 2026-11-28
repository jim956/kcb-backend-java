package cn.kcb.timetable.controller;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.MatchResult;
import cn.kcb.timetable.service.SharingService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/social")
public class InternalSocialController {
    private final SharingService sharing;

    public InternalSocialController(SharingService sharing) {
        this.sharing = sharing;
    }

    @GetMapping("/visible")
    public List<String> visible(@RequestParam("owner") long owner) {
        return sharing.visible(owner);
    }

    @GetMapping("/members")
    public List<Long> members(@RequestParam("viewer") long viewer, @RequestParam("group") long group) {
        return sharing.members(viewer, group);
    }

    @GetMapping("/conversation-members")
    public List<Long> conversationMembers(@RequestParam("viewer") long viewer,
                                          @RequestParam("conversation") String conversation) {
        return sharing.conversationMembers(viewer, conversation);
    }

    @GetMapping("/connected")
    public boolean connected(@RequestParam("a") long a, @RequestParam("b") long b) {
        return sharing.connected(a, b);
    }

    @PostMapping("/match")
    public MatchResult match(@RequestParam("viewer") long viewer,
                             @RequestBody AvailabilityMatch match) {
        return sharing.match(viewer, match);
    }
}