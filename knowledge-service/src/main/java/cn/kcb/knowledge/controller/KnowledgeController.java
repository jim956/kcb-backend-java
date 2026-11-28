package cn.kcb.knowledge.controller;

import cn.kcb.common.api.GraphHit;
import cn.kcb.common.api.KnowledgeCitation;
import cn.kcb.common.api.KnowledgeDoc;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.api.KnowledgeSegment;
import cn.kcb.knowledge.entity.KnowledgeRequest;
import cn.kcb.knowledge.service.CurrentUserService;
import cn.kcb.knowledge.service.KnowledgeService;
import cn.kcb.knowledge.service.ProjectionService;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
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
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final KnowledgeService knowledge;
    private final ObjectProvider<ProjectionService> projections;
    private final CurrentUserService users;

    public KnowledgeController(KnowledgeService knowledge,
                               ObjectProvider<ProjectionService> projections,
                               CurrentUserService users) {
        this.knowledge = knowledge;
        this.projections = projections;
        this.users = users;
    }

    @GetMapping
    public List<KnowledgeDoc> list(@RequestHeader("Authorization") String authorization) {
        return knowledge.list(users.id(authorization));
    }

    @PostMapping
    public Map<String, String> create(@RequestHeader("Authorization") String authorization,
                                      @RequestBody KnowledgeRequest request) {
        return Map.of("id", knowledge.save(users.id(authorization), authorization, null,
                request.fileId()));
    }

    @PutMapping("/{id}")
    public void replace(@RequestHeader("Authorization") String authorization,
                        @PathVariable String id,
                        @RequestBody KnowledgeRequest request) {
        knowledge.save(users.id(authorization), authorization, id, request.fileId());
    }

    @DeleteMapping("/{id}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable String id) {
        knowledge.delete(users.id(authorization), id);
    }

    @PostMapping("/search")
    public List<KnowledgeCitation> find(@RequestHeader("Authorization") String authorization,
                                        @RequestBody KnowledgeFind find) {
        return knowledge.find(users.id(authorization), find);
    }

    @GetMapping("/{id}/versions/{version}/chunks/{position}")
    public KnowledgeSegment cite(@RequestHeader("Authorization") String authorization,
                                 @PathVariable String id,
                                 @PathVariable long version,
                                 @PathVariable int position) {
        return knowledge.citation(users.id(authorization), id, version, position);
    }

    @GetMapping("/graph")
    public List<GraphHit> graph(@RequestHeader("Authorization") String authorization,
                                @RequestParam String teacher) {
        ProjectionService projection = projections.getIfAvailable();
        if (projection == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return projection.graph(users.id(authorization), teacher);
    }
}