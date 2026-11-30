package cn.kcb.knowledge.service;

import java.util.List;
import java.util.Map;

public interface AdminKnowledgeService {
    List<Map<String, Object>> documents(Long owner, String state, String query,
                                         int offset, int limit);

    List<Map<String, Object>> export(Long owner, String state, String query);

    Map<String, Object> document(String id);

    List<Map<String, Object>> chunks(String id, Long version, int limit);

    void retry(String id);

    void delete(String id);

    Map<String, Object> batchDelete(List<String> ids);
}