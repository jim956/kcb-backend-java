package cn.kcb.chat.controller;

import cn.kcb.chat.entity.ArchiveMapping;
import cn.kcb.chat.entity.ArchivePreview;
import cn.kcb.chat.entity.ArchiveSummary;
import cn.kcb.chat.entity.FileId;
import cn.kcb.chat.service.ArchiveService;
import cn.kcb.chat.service.CurrentUserService;
import cn.kcb.chat.service.MessageSearchService;
import cn.kcb.common.api.SearchFilter;
import cn.kcb.common.api.SearchHit;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ArchiveController {
    private final ArchiveService archives;
    private final MessageSearchService search;
    private final CurrentUserService users;

    public ArchiveController(ArchiveService archives, MessageSearchService search,
                             CurrentUserService users) {
        this.archives = archives;
        this.search = search;
        this.users = users;
    }

    @GetMapping("/archives")
    public List<ArchiveSummary> list(@RequestHeader("Authorization") String authorization) {
        return archives.list(users.id(authorization));
    }

    @PostMapping("/archives")
    public ArchivePreview open(@RequestHeader("Authorization") String authorization,
                               @RequestBody FileId file) throws Exception {
        return archives.open(users.id(authorization), authorization, file.fileId());
    }

    @PostMapping("/archives/{id}/preview")
    public ArchivePreview parse(@RequestHeader("Authorization") String authorization,
                                @PathVariable String id,
                                @RequestParam(defaultValue = "false") boolean confirm,
                                @RequestBody ArchiveMapping mapping) throws Exception {
        return archives.parse(users.id(authorization), id, mapping, confirm);
    }

    @DeleteMapping("/archives/{id}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable String id) {
        archives.delete(users.id(authorization), id);
    }

    @PostMapping("/message-search")
    public List<SearchHit> find(@RequestHeader("Authorization") String authorization,
                                @RequestBody SearchFilter filter) {
        return search.search(users.id(authorization), filter);
    }

    @GetMapping("/message-search/context")
    public List<SearchHit> context(@RequestHeader("Authorization") String authorization,
                                   @RequestParam String source,
                                   @RequestParam String scope,
                                   @RequestParam long seq) {
        return search.context(users.id(authorization), source, scope, seq);
    }
}