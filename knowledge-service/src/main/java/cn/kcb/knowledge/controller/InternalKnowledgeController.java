package cn.kcb.knowledge.controller;

import cn.kcb.common.api.GraphHit;
import cn.kcb.common.api.KnowledgeCitation;
import cn.kcb.common.api.KnowledgeDoc;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.api.KnowledgeSegment;
import cn.kcb.knowledge.service.KnowledgeService;
import cn.kcb.knowledge.service.ProjectionService;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/internal/knowledge")
public class InternalKnowledgeController {
    private final KnowledgeService knowledge;
    private final ObjectProvider<ProjectionService> projections;

    public InternalKnowledgeController(KnowledgeService knowledge,
                                       ObjectProvider<ProjectionService> projections) {
        this.knowledge = knowledge;
        this.projections = projections;
    }

    @GetMapping("/documents")
    public List<KnowledgeDoc> documents(@RequestParam("owner") long owner) {
        return knowledge.list(owner);
    }

    @PostMapping("/find")
    public List<KnowledgeCitation> find(@RequestParam("owner") long owner,
                                        @RequestBody KnowledgeFind find) {
        return knowledge.find(owner, find);
    }

    @GetMapping("/citation")
    public KnowledgeSegment citation(@RequestParam("owner") long owner,
                                     @RequestParam("doc") String doc,
                                     @RequestParam("version") long version,
                                     @RequestParam("position") int position) {
        return knowledge.citation(owner, doc, version, position);
    }

    @GetMapping("/graph")
    public List<GraphHit> graph(@RequestParam("owner") long owner,
                                @RequestParam("teacher") String teacher) {
        ProjectionService projection = projections.getIfAvailable();
        if (projection == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return projection.graph(owner, teacher);
    }
}