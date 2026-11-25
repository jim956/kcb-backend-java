package cn.kcb.timetable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("mysql")
public class AssistantTools {
    private final Assistant assistant;
    private final String secret;
    public AssistantTools(Assistant assistant,@Value("${KCB_AGENT_KEY:}")String secret){this.assistant=assistant;this.secret=secret;}
    @GetMapping("/internal/ai/runs/{run}/tools/{domain}")
    Object tool(@RequestHeader("X-Agent-Key")String key,@PathVariable String run,@PathVariable String domain)throws Exception{
        if(secret.isBlank() || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),key.getBytes(StandardCharsets.UTF_8)))throw Sharing.denied();
        return assistant.tool(run,domain);
    }
}
