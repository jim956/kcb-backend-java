package cn.kcb.chat.controller;

import cn.kcb.chat.service.MessageSearchService;
import cn.kcb.common.api.SearchFilter;
import cn.kcb.common.api.SearchHit;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/chat")
public class InternalChatController {
    private final MessageSearchService search;

    public InternalChatController(MessageSearchService search) {
        this.search = search;
    }

    @PostMapping("/search")
    public List<SearchHit> search(@RequestParam("owner") long owner,
                                  @RequestBody SearchFilter filter) {
        return search.search(owner, filter);
    }

    @GetMapping("/context")
    public List<SearchHit> context(@RequestParam("owner") long owner,
                                   @RequestParam("source") String source,
                                   @RequestParam("scope") String scope,
                                   @RequestParam("seq") long seq) {
        return search.context(owner, source, scope, seq);
    }
}