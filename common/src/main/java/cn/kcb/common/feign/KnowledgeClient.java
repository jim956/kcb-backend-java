package cn.kcb.common.feign;

import cn.kcb.common.api.GraphHit;
import cn.kcb.common.api.KnowledgeCitation;
import cn.kcb.common.api.KnowledgeDoc;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.api.KnowledgeSegment;
import cn.kcb.common.config.InternalFeignConfiguration;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "kcb-knowledge", contextId = "knowledgeClient", path = "/internal/knowledge",
        configuration = InternalFeignConfiguration.class)
public interface KnowledgeClient {
    @GetMapping("/documents")
    List<KnowledgeDoc> documents(@RequestParam("owner") long owner);

    @PostMapping("/find")
    List<KnowledgeCitation> find(@RequestParam("owner") long owner, @RequestBody KnowledgeFind find);

    @GetMapping("/citation")
    KnowledgeSegment citation(@RequestParam("owner") long owner,
                              @RequestParam("doc") String doc,
                              @RequestParam("version") long version,
                              @RequestParam("position") int position);

    @GetMapping("/graph")
    List<GraphHit> graph(@RequestParam("owner") long owner, @RequestParam("teacher") String teacher);
}