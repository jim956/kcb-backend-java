package cn.kcb.chat.service.impl;

import cn.kcb.chat.mapper.ArchiveMapper;
import cn.kcb.chat.mapper.ChatMapper;
import cn.kcb.chat.service.AdminChatService;
import com.mongodb.client.model.Accumulators;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Filters.or;
import static com.mongodb.client.model.Projections.include;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.unset;

@Service
@RequiredArgsConstructor
public class AdminChatServiceImpl implements AdminChatService {
    private static final int MAX_PAGE = 500;
    private final ArchiveMapper archives;
    private final ChatMapper chat;

    @Override
    public List<Map<String, Object>> archives(Long owner, String state, String query,
                                              int offset, int limit) {
        archives.indexes();
        return findArchives(owner, state, query, offset, page(limit));
    }

    @Override
    public List<Map<String, Object>> exportArchives(Long owner, String state) {
        archives.indexes();
        return findArchives(owner, state, "", 0, 10000);
    }

    private List<Map<String, Object>> findArchives(Long owner, String state, String query,
                                                   int offset, int limit) {
        List<Bson> filters = new ArrayList<>();
        if (owner != null) {
            filters.add(eq("owner", owner));
        }
        if (state != null && !state.isBlank()) {
            filters.add(eq("state", state));
        } else {
            filters.add(ne("state", "deleted"));
        }
        String keyword = query == null ? "" : query.strip();
        if (!keyword.isEmpty()) {
            filters.add(or(eq("_id", keyword), eq("fileId", keyword)));
        }
        List<Document> rows = archives.archives()
                .find(all(filters))
                .projection(include("_id", "owner", "state", "fileId", "headers"))
                .sort(Sorts.ascending("_id"))
                .skip(Math.max(0, offset))
                .limit(limit)
                .into(new ArrayList<>());
        return rows.stream().map(this::archiveView).toList();
    }

    @Override
    public Map<String, Object> archive(String id) {
        Document row = requiredArchive(id);
        Map<String, Object> view = archiveView(row);
        view.put("rows", archives.rows().countDocuments(
                and(eq("archive", id), ne("deleted", true))));
        view.put("pendingIndex", archives.rows().countDocuments(
                and(eq("archive", id), eq("indexed", false), ne("deleted", true))));
        return view;
    }

    @Override
    public List<Map<String, Object>> archiveRows(String id, int offset, int limit) {
        requiredArchive(id);
        List<Document> rows = archives.rows()
                .find(and(eq("archive", id), ne("deleted", true)))
                .sort(Sorts.ascending("seq"))
                .skip(Math.max(0, offset))
                .limit(page(limit))
                .into(new ArrayList<>());
        return rows.stream().map(this::rowView).toList();
    }

    @Override
    public List<Map<String, Object>> exportArchiveRows(String id) {
        requiredArchive(id);
        List<Document> rows = archives.rows()
                .find(and(eq("archive", id), ne("deleted", true)))
                .sort(Sorts.ascending("seq"))
                .limit(10000)
                .into(new ArrayList<>());
        return rows.stream().map(this::rowView).toList();
    }

    @Override
    public void deleteArchive(String id) {
        requiredArchive(id);
        archives.archives().updateOne(eq("_id", id),
                combine(set("state", "deleted"), unset("raw")));
        archives.rows().updateMany(eq("archive", id),
                combine(set("deleted", true), set("indexed", false)));
    }

    @Override
    public Map<String, Object> batchDeleteArchives(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw bad("请选择档案");
        }
        if (ids.size() > 200) {
            throw bad("单次最多删除 200 个档案");
        }
        List<String> deleted = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (String id : ids) {
            try {
                deleteArchive(id);
                deleted.add(id);
            } catch (ResponseStatusException e) {
                skipped.add(Map.of("id", Objects.toString(id, ""),
                        "reason", Objects.toString(e.getReason(), "删除失败")));
            }
        }
        return Map.of("deleted", deleted, "skipped", skipped);
    }

    @Override
    public List<Map<String, Object>> conversations(int limit) {
        List<Bson> pipeline = List.of(
                Aggregates.match(ne("deleted", true)),
                Aggregates.group("$conversation",
                        Accumulators.sum("messages", 1),
                        Accumulators.max("lastSeq", "$seq"),
                        Accumulators.max("lastTime", "$time")),
                Aggregates.sort(Sorts.descending("lastSeq")),
                Aggregates.limit(page(limit)));
        List<Document> rows = chat.messages().aggregate(pipeline).into(new ArrayList<>());
        return rows.stream().map(row -> {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("conversation", row.get("_id"));
            view.put("messages", row.get("messages"));
            view.put("lastSeq", row.get("lastSeq"));
            view.put("lastTime", row.get("lastTime"));
            return view;
        }).toList();
    }

    @Override
    public List<Map<String, Object>> messages(String conversation, long after, int limit) {
        if (conversation == null || conversation.isBlank()) {
            throw bad("请指定会话");
        }
        List<Document> rows = chat.messages()
                .find(and(eq("conversation", conversation), com.mongodb.client.model.Filters.gt("seq", after)))
                .sort(Sorts.ascending("seq"))
                .limit(page(limit))
                .into(new ArrayList<>());
        return rows.stream().map(this::messageView).toList();
    }

    @Override
    public List<Map<String, Object>> exportMessages(String conversation) {
        if (conversation == null || conversation.isBlank()) {
            throw bad("请指定会话");
        }
        List<Document> rows = chat.messages()
                .find(eq("conversation", conversation))
                .sort(Sorts.ascending("seq"))
                .limit(10000)
                .into(new ArrayList<>());
        return rows.stream().map(this::messageView).toList();
    }

    @Override
    public void deleteMessage(String conversation, long seq) {
        int changed = (int) chat.messages().updateOne(
                eq("_id", conversation + ":" + seq),
                combine(set("deleted", true), set("indexed", false)))
                .getModifiedCount();
        if (changed == 0) {
            var existing = chat.messages().find(eq("_id", conversation + ":" + seq)).first();
            if (existing == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "消息不存在");
            }
        }
    }

    @Override
    public Map<String, Object> batchDeleteMessages(String conversation, List<Long> seqs) {
        if (conversation == null || conversation.isBlank()) {
            throw bad("请指定会话");
        }
        if (seqs == null || seqs.isEmpty()) {
            throw bad("请选择消息");
        }
        if (seqs.size() > 200) {
            throw bad("单次最多删除 200 条消息");
        }
        long changed = chat.messages().updateMany(
                and(eq("conversation", conversation), in("seq", seqs), ne("deleted", true)),
                combine(set("deleted", true), set("indexed", false)))
                .getModifiedCount();
        return Map.of("deleted", changed);
    }

    @Override
    public Map<String, Object> stats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("archives", archives.archives().countDocuments(ne("state", "deleted")));
        result.put("archiveRows", archives.rows().countDocuments(ne("deleted", true)));
        result.put("messages", chat.messages().countDocuments(ne("deleted", true)));
        return result;
    }

    private Document requiredArchive(String id) {
        Document row = id == null ? null : archives.archives().find(eq("_id", id)).first();
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "档案不存在");
        }
        return row;
    }

    private Map<String, Object> archiveView(Document row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getString("_id"));
        view.put("owner", row.get("owner"));
        view.put("state", row.getString("state"));
        view.put("fileId", row.getString("fileId"));
        view.put("headers", row.getList("headers", String.class));
        return view;
    }

    private Map<String, Object> rowView(Document row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getString("_id"));
        view.put("archive", row.getString("archive"));
        view.put("owner", row.get("owner"));
        view.put("seq", row.get("seq"));
        view.put("sender", row.getString("sender"));
        view.put("rawSender", row.getString("rawSender"));
        view.put("rawTime", row.getString("rawTime"));
        view.put("text", row.getString("text"));
        view.put("time", row.getString("time"));
        view.put("indexed", row.get("indexed"));
        return view;
    }

    private Map<String, Object> messageView(Document row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getString("_id"));
        view.put("conversation", row.getString("conversation"));
        view.put("seq", row.get("seq"));
        view.put("sender", row.get("sender"));
        view.put("text", row.getString("text"));
        view.put("time", row.getString("time"));
        view.put("quote", row.get("quote"));
        view.put("summary", row.getString("summary"));
        view.put("deleted", row.get("deleted"));
        return view;
    }

    private static Bson all(List<Bson> filters) {
        return filters.isEmpty() ? new Document() : and(filters);
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}