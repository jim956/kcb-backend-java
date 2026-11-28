package cn.kcb.assistant.controller;

import cn.kcb.assistant.service.AssistantService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AssistantToolsController {
    private final AssistantService assistant;
    private final byte[] secret;

    public AssistantToolsController(AssistantService assistant,
                                    @Value("${KCB_AGENT_KEY:}") String secret) {
        this.assistant = assistant;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/internal/ai/runs/{run}/tools/{domain}")
    public Object tool(@RequestHeader("X-Agent-Key") String key,
                       @PathVariable String run,
                       @PathVariable String domain) throws Exception {
        if (secret.length == 0 || !MessageDigest.isEqual(secret,
                key.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return assistant.tool(run, domain);
    }
}