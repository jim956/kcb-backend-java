package cn.kcb.knowledge.service;

import cn.kcb.common.api.KnowledgeCitation;
import cn.kcb.common.api.KnowledgeDoc;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.api.KnowledgeSegment;
import java.util.List;

public interface KnowledgeService {
    List<KnowledgeDoc> list(long owner);

    String save(long owner, String authorization, String existing, String fileId);

    void delete(long owner, String id);

    List<KnowledgeCitation> find(long owner, KnowledgeFind find);

    KnowledgeSegment citation(long owner, String id, long version, int position);
}