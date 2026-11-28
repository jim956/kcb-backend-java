package cn.kcb.knowledge.controller;

import cn.kcb.knowledge.entity.ProjectionEvent;
import cn.kcb.knowledge.service.ProjectionService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/projections")
@ConditionalOnProperty(name = "kcb.projections", havingValue = "true")
public class ProjectionController {
    private final ProjectionService projections;
    private final byte[] key;

    public ProjectionController(ProjectionService projections,
                                @Value("${KCB_PROJECTION_KEY:projection-dev-key}") String key) {
        this.projections = projections;
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping
    public void apply(@RequestHeader("X-Projection-Key") String provided,
                      @RequestBody ProjectionEvent event) {
        if (!MessageDigest.isEqual(key, provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        projections.apply(event);
    }
}