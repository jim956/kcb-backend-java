package cn.kcb.chat.service.impl;

import cn.kcb.chat.entity.ArchiveSummary;
import cn.kcb.chat.mapper.ArchiveMapper;
import cn.kcb.chat.mapper.ChatMapper;
import cn.kcb.chat.service.ArchiveService;
import cn.kcb.chat.service.ChatService;
import cn.kcb.chat.service.MessageSearchService;
import cn.kcb.common.api.SearchFilter;
import cn.kcb.common.api.SearchHit;
import com.fasterxml.jackson.databind.JsonNode;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.gte;
import static com.mongodb.client.model.Filters.lt;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.set;

@Service
public class MessageSearchServiceImpl implements MessageSearchService {
    private final ChatMapper chat;
    private final ArchiveMapper archives;
    private final ChatService chatService;
    private final ArchiveService archiveService;
    private final RestClient search;
    private boolean mapped;

    public MessageSearchServiceImpl(ChatMapper chat, ArchiveMapper archives, ChatService chatService,
                                    ArchiveService archiveService,
                                    @Qualifier("searchRestClient") RestClient search) {
        this.chat = chat;
        this.archives = archives;
        this.chatService = chatService;
        this.archiveService = archiveService;
        this.search = search;
    }

    private void mapping(String source) {
        Map<String, Object> properties = new HashMap<>();
        for (String field : List.of("scope", "sender", "owner")) {
            properties.put(field, Map.of("type", "keyword"));
        }
        properties.put("text", Map.of("type", "text"));
        properties.put("seq", Map.of("type", "long"));
        properties.put("time", Map.of("type", "date"));
        try {
            search.put().uri("/kcb-" + source)
                    .body(Map.of("mappings", Map.of("properties", properties)))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException e) {
            if (!e.getResponseBodyAsString().contains("resource_already_exists_exception")) {
                throw e;
            }
        }
    }

    private static String collection(String source) {
        return source.equals("chat") ? "messages" : "archive_rows";
    }

    @Scheduled(fixedDelay = 5000)
    void index() {
        for (String source : List.of("chat", "archive")) {
            var collection = source.equals("chat") ? chat.messages() : archives.rows();
            var rows = collection.find(eq("indexed", false)).limit(100)
                    .into(new ArrayList<Document>());
            if (rows.isEmpty()) {
                continue;
            }
            if (!mapped) {
                mapping("chat");
                mapping("archive");
                mapped = true;
            }
            for (var row : rows) {
                String path = "/kcb-" + source + "/_doc/{id}?refresh=wait_for";
                boolean deleted = Boolean.TRUE.equals(row.getBoolean("deleted"));
                if (deleted) {
                    try {
                        search.delete().uri(path, row.getString("_id")).retrieve().toBodilessEntity();
                    } catch (HttpClientErrorException.NotFound ignored) {
                    }
                } else {
                    var body = Map.of(
                            "scope", row.getString(source.equals("chat") ? "conversation" : "archive"),
                            "sender", String.valueOf(row.get("sender")),
                            "owner", String.valueOf(row.get("owner")),
                            "seq", row.getLong("seq"),
                            "text", row.getString("text"),
                            "time", row.getString("time"));
                    search.put().uri(path, row.getString("_id")).body(body)
                            .retrieve().toBodilessEntity();
                }
                collection.updateOne(and(eq("_id", row.getString("_id")),
                                deleted ? eq("deleted", true) : ne("deleted", true)),
                        set("indexed", true));
            }
        }
    }

    private void allowed(long owner, String source, String scope) {
        if (source.equals("chat")) {
            chatService.check(owner, scope);
        } else if (source.equals("archive")) {
            archiveService.owned(owner, scope);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public List<SearchHit> search(long owner, SearchFilter filter) {
        List<SearchHit> out = new ArrayList<>();
        for (String source : List.of("chat", "archive")) {
            boolean chatDomain = source.equals("chat");
            if ((chatDomain && filter.archive() != null)
                    || (!chatDomain && filter.conversation() != null)) {
                continue;
            }
            List<String> scopes = chatDomain
                    ? chatService.visible(owner)
                    : archiveService.list(owner).stream().map(ArchiveSummary::id).toList();
            String specific = chatDomain ? filter.conversation() : filter.archive();
            if (specific != null) {
                scopes = scopes.contains(specific) ? List.of(specific) : List.of();
            }
            if (scopes.isEmpty()) {
                continue;
            }
            List<Object> filters = new ArrayList<>();
            filters.add(Map.of("terms", Map.of("scope", scopes)));
            if (!chatDomain) {
                filters.add(Map.of("term", Map.of("owner", Long.toString(owner))));
            }
            if (filter.sender() != null && !filter.sender().isBlank()) {
                filters.add(Map.of("term", Map.of("sender", filter.sender())));
            }
            Map<String, String> range = new HashMap<>();
            if (filter.from() != null && !filter.from().isBlank()) {
                range.put("gte", filter.from());
            }
            if (filter.to() != null && !filter.to().isBlank()) {
                range.put("lte", filter.to());
            }
            if (!range.isEmpty()) {
                filters.add(Map.of("range", Map.of("time", range)));
            }
            var body = Map.of("size", 50, "query", Map.of("bool",
                    Map.of("must", Map.of("match", Map.of("text", filter.query())),
                            "filter", filters)));
            JsonNode hits;
            try {
                hits = search.post().uri("/kcb-" + source + "/_search").body(body)
                        .retrieve().body(JsonNode.class);
            } catch (HttpClientErrorException.NotFound e) {
                continue;
            }
            var collection = source.equals("chat") ? chat.messages() : archives.rows();
            for (var hit : hits.path("hits").path("hits")) {
                var row = collection.find(and(eq("_id", hit.path("_id").asText()),
                        ne("deleted", true))).first();
                if (row == null) {
                    continue;
                }
                String scope = row.getString(chatDomain ? "conversation" : "archive");
                allowed(owner, source, scope);
                out.add(hit(source, scope, row));
            }
        }
        return out;
    }

    private SearchHit hit(String source, String scope, Document row) {
        return new SearchHit(source, scope, row.getLong("seq"),
                String.valueOf(row.get("sender")), row.getString("time"), row.getString("text"));
    }

    @Override
    public List<SearchHit> context(long owner, String source, String scope, long seq) {
        allowed(owner, source, scope);
        var collection = source.equals("chat") ? chat.messages() : archives.rows();
        var filter = and(eq(source.equals("chat") ? "conversation" : "archive", scope),
                ne("deleted", true));
        List<Document> documents = collection.find(and(filter, lt("seq", seq)))
                .sort(Sorts.descending("seq")).limit(3).into(new ArrayList<>());
        Collections.reverse(documents);
        collection.find(and(filter, gte("seq", seq))).sort(Sorts.ascending("seq"))
                .limit(4).into(documents);
        return documents.stream().map(r -> hit(source, scope, r)).toList();
    }
}