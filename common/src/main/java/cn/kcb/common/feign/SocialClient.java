package cn.kcb.common.feign;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.MatchResult;
import cn.kcb.common.config.InternalFeignConfiguration;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "kcb-timetable", contextId = "socialClient", path = "/internal/social",
        configuration = InternalFeignConfiguration.class)
public interface SocialClient {
    @GetMapping("/visible")
    List<String> visible(@RequestParam("owner") long owner);

    @GetMapping("/members")
    List<Long> members(@RequestParam("viewer") long viewer, @RequestParam("group") long group);

    @GetMapping("/conversation-members")
    List<Long> conversationMembers(@RequestParam("viewer") long viewer,
                                   @RequestParam("conversation") String conversation);

    @GetMapping("/connected")
    boolean connected(@RequestParam("a") long a, @RequestParam("b") long b);

    @PostMapping("/match")
    MatchResult match(@RequestParam("viewer") long viewer, @RequestBody AvailabilityMatch match);
}