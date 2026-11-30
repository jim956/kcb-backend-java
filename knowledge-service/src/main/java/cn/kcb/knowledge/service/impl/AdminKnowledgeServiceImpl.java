package cn.kcb.knowledge.service.impl;

import cn.kcb.knowledge.entity.KnowledgeChunkEntity;
import cn.kcb.knowledge.entity.KnowledgeDocEntity;
import cn.kcb.knowledge.mapper.KnowledgeChunkMapper;
import cn.kcb.knowledge.mapper.KnowledgeDocMapper;
import cn.kcb.knowledge.service.AdminKnowledgeService;
import cn.kcb.knowledge.service.KnowledgeService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminKnowledgeServiceImpl implements AdminKnowledgeService {
    private static final int MAX_PAGE = 500;
    private final KnowledgeDocMapper docs;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeService knowledge;

    @Override
    public List<Map<String, Object>> documents(Long owner, String state, String query,
                                                int offset, int limit) {
        return docs.adminPage(owner, state, query, Math.max(0, offset), page(limit));
    }

    @Override
    public List<Map<String, Object>> export(Long owner, String state, String query) {
        return docs.exportRows(owner, state, query);
    }

    @Override
    public Map<String, Object> document(String id) {
        KnowledgeDocEntity doc = required(id);
        Map<String, Object> view = view(doc);
        view.put("chunkCount", chunks.countByDoc(id));
        return view;
    }

    @Override
    public List<Map<String, Object>> chunks(String id, Long version, int limit) {
        KnowledgeDocEntity doc = required(id);
        long selected = version == null ? doc.getVersion() : version;
        return chunks.select(id, selected).stream().limit(page(limit)).map(this::chunkView).toList();
    }

    @Override
    @Transactional
    public void retry(String id) {
        required(id);
        chunks.deleteByDoc(id);
        if (docs.retry(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "仅失败状态的文档可重试");
        }
    }

    @Override
    @Transactional
    public void delete(String id) {
        KnowledgeDocEntity doc = required(id);
        knowledge.delete(doc.getOwner(), id);
    }

    @Override
    @Transactional
    public Map<String, Object> batchDelete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择文档");
        }
        if (ids.size() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "单次最多删除 200 个文档");
        }
        List<String> deleted = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (String id : ids) {
            try {
                delete(id);
                deleted.add(id);
            } catch (ResponseStatusException e) {
                skipped.add(Map.of("id", Objects.toString(id, ""),
                        "reason", Objects.toString(e.getReason(), "删除失败")));
            }
        }
        return Map.of("deleted", deleted, "skipped", skipped);
    }

    private KnowledgeDocEntity required(String id) {
        KnowledgeDocEntity doc = id == null ? null : docs.findAny(id);
        if (doc == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在");
        }
        return doc;
    }

    private Map<String, Object> view(KnowledgeDocEntity doc) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", doc.getId());
        view.put("owner", doc.getOwner());
        view.put("fileId", doc.getFileId());
        view.put("name", doc.getName());
        view.put("version", doc.getVersion());
        view.put("state", doc.getState());
        view.put("mediaType", doc.getMediaType());
        view.put("error", doc.getError());
        view.put("claimed", doc.getClaimed());
        return view;
    }

    private Map<String, Object> chunkView(KnowledgeChunkEntity chunk) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("doc", chunk.getDoc());
        view.put("version", chunk.getVersion());
        view.put("position", chunk.getPosition());
        view.put("page", chunk.getPage());
        view.put("text", chunk.getText());
        return view;
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }
}