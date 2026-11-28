package cn.kcb.assistant.controller;

import cn.kcb.assistant.dto.Anchor;
import cn.kcb.assistant.dto.AssistantStart;
import cn.kcb.assistant.dto.Branch;
import cn.kcb.assistant.dto.Evidence;
import cn.kcb.assistant.dto.History;
import cn.kcb.assistant.dto.Reference;
import cn.kcb.assistant.dto.Room;
import cn.kcb.assistant.dto.Run;
import cn.kcb.assistant.dto.Title;
import cn.kcb.assistant.service.AssistantService;
import cn.kcb.assistant.service.CurrentUserService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/ai")
public class AssistantController {
    private final AssistantService assistant;
    private final CurrentUserService users;

    public AssistantController(AssistantService assistant, CurrentUserService users) {
        this.assistant = assistant;
        this.users = users;
    }

    @GetMapping("/rooms")
    public List<Room> rooms(@RequestHeader("Authorization") String authorization) {
        return assistant.rooms(users.id(authorization));
    }

    @PostMapping("/rooms")
    public Branch create(@RequestHeader("Authorization") String authorization,
                         @RequestBody Title title) {
        return assistant.room(users.id(authorization), title.title());
    }

    @GetMapping("/rooms/{id}/branches")
    public List<Branch> branches(@RequestHeader("Authorization") String authorization,
                                 @PathVariable String id) {
        return assistant.branches(users.id(authorization), id);
    }

    @PostMapping("/branches")
    public Branch branch(@RequestHeader("Authorization") String authorization,
                         @RequestBody Anchor anchor) {
        return assistant.branch(users.id(authorization), anchor.room(), anchor.message());
    }

    @GetMapping("/branches/{id}/messages")
    public List<History> history(@RequestHeader("Authorization") String authorization,
                                 @PathVariable String id) {
        return assistant.history(users.id(authorization), id);
    }

    @GetMapping("/messages/{id}/sources")
    public List<Reference> references(@RequestHeader("Authorization") String authorization,
                                      @PathVariable String id) throws Exception {
        return assistant.references(users.id(authorization), id);
    }

    @GetMapping("/messages/{id}/sources/{domain}/{index}")
    public Evidence source(@RequestHeader("Authorization") String authorization,
                           @PathVariable String id,
                           @PathVariable String domain,
                           @PathVariable int index) throws Exception {
        return assistant.resolve(users.id(authorization), id, domain, index);
    }

    @PostMapping("/runs")
    public Map<String, String> start(@RequestHeader("Authorization") String authorization,
                                     @RequestBody AssistantStart start) {
        return Map.of("runId", assistant.start(users.id(authorization), authorization, start));
    }

    @GetMapping("/runs/{id}")
    public Run run(@RequestHeader("Authorization") String authorization,
                   @PathVariable String id) {
        return assistant.run(users.id(authorization), id);
    }

    @GetMapping(value = "/runs/{id}/events", produces = "text/event-stream;charset=UTF-8")
    public StreamingResponseBody events(@RequestHeader("Authorization") String authorization,
                                        @PathVariable String id,
                                        @RequestParam(defaultValue = "0") long after,
                                        @RequestHeader(name = "Last-Event-ID", defaultValue = "0")
                                        long last) {
        long owner = users.id(authorization);
        assistant.run(owner, id);
        return output -> {
            long cursor = Math.max(after, last);
            long until = System.currentTimeMillis() + 20000;
            while (System.currentTimeMillis() < until) {
                var run = assistant.run(owner, id);
                var batch = assistant.events(id, cursor);
                for (var event : batch) {
                    var frame = "id: " + event.seq() + "\ndata: {\"type\":\"" + event.type()
                            + "\",\"time\":\"" + event.time() + "\",\"body\":" + event.body()
                            + "}\n\n";
                    output.write(frame.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                    cursor = event.seq();
                }
                if (!run.state().equals("running") && batch.size() < 100) {
                    output.write("data: {\"type\":\"snapshot\"}\n\n"
                            .getBytes(StandardCharsets.UTF_8));
                    output.flush();
                    return;
                }
                if (batch.isEmpty()) {
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        };
    }
}