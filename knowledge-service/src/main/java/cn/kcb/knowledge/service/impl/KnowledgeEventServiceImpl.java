package cn.kcb.knowledge.service.impl;

import cn.kcb.knowledge.mapper.KnowledgeEventMapper;
import cn.kcb.knowledge.service.KnowledgeEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KnowledgeEventServiceImpl implements KnowledgeEventService {
    private final KnowledgeEventMapper events;

    @Override
    public void ingest(String id, String doc, long version, boolean deleted) {
        events.insertIgnore(id, doc, version, deleted, "term");
    }
}