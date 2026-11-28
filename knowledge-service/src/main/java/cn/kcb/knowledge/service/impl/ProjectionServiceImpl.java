package cn.kcb.knowledge.service.impl;

import cn.kcb.common.api.GraphHit;
import cn.kcb.common.api.ProjectionPiece;
import cn.kcb.common.api.ProjectionSource;
import cn.kcb.common.api.TermSnapshot;
import cn.kcb.common.feign.TimetableClient;
import cn.kcb.knowledge.config.RabbitConfig;
import cn.kcb.knowledge.entity.KnowledgeChunkEntity;
import cn.kcb.knowledge.entity.KnowledgeDocEntity;
import cn.kcb.knowledge.entity.KnowledgeEventEntity;
import cn.kcb.knowledge.entity.ProjectionEvent;
import cn.kcb.knowledge.mapper.KnowledgeChunkMapper;
import cn.kcb.knowledge.mapper.KnowledgeDocMapper;
import cn.kcb.knowledge.mapper.KnowledgeEventMapper;
import cn.kcb.knowledge.mapper.ProjectionCheckpointMapper;
import cn.kcb.knowledge.service.ProjectionService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import com.xxl.job.core.handler.annotation.XxlJob;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.neo4j.driver.Driver;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
@ConditionalOnProperty(name = "kcb.projections", havingValue = "true")
public class ProjectionServiceImpl implements ProjectionService {
    private final KnowledgeDocMapper docs;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeEventMapper events;
    private final ProjectionCheckpointMapper checkpoints;
    private final TimetableClient timetable;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;
    private final Driver neo;
    private final RestClient search;

    public ProjectionServiceImpl(KnowledgeDocMapper docs, KnowledgeChunkMapper chunks,
                                 KnowledgeEventMapper events,
                                 ProjectionCheckpointMapper checkpoints,
                                 TimetableClient timetable, RabbitTemplate rabbit, ObjectMapper json,
                                 Driver neo,
                                 @Qualifier("searchRestClient") RestClient search) {
        this.docs = docs;
        this.chunks = chunks;
        this.events = events;
        this.checkpoints = checkpoints;
        this.timetable = timetable;
        this.rabbit = rabbit;
        this.json = json;
        this.neo = neo;
        this.search = search;
    }

    @Override
    @Transactional
    public void apply(ProjectionEvent event) {
        if (!Set.of("document", "term").contains(event.domain())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        TermSnapshot source = snapshot(event.domain(), event.doc(), true);
        if (source == null) {
            return;
        }
        if (event.version() > source.version()
                || (event.version() < source.version() && !event.deleted())) {
            return;
        }
        Long checkpoint = checkpoints.version(event.domain(), event.doc());
        if (checkpoint != null && checkpoint >= event.version()) {
            return;
        }
        boolean remove = event.deleted() || source.state().equals("deleted");
        String sourceId = event.domain() + ":" + event.doc();
        Map<String, Object> params = Map.of("source", sourceId, "version", event.version(),
                "owner", source.owner());
        try (var session = neo.session()) {
            session.executeWrite(tx -> {
                tx.run("MATCH (x:Evidence {source:$source}) WHERE x.version <= $version "
                        + "DETACH DELETE x", params).consume();
                if (!remove && source.state().equals("ready")) {
                    for (ProjectionPiece piece : pieces(event)) {
                        Map<String, Object> map = new HashMap<>(params);
                        map.put("position", piece.position());
                        map.put("page", piece.page());
                        map.put("course", normalized(piece.course()));
                        map.put("teacher", normalized(piece.teacher()));
                        map.put("location", normalized(piece.location()));
                        tx.run("""
                                CREATE (x:Evidence {source:$source,version:$version,owner:$owner,
                                  position:$position,page:$page,course:$course,teacher:$teacher,
                                  location:$location})
                                FOREACH (ignore IN CASE WHEN $teacher='' THEN [] ELSE [1] END |
                                  MERGE (t:Teacher {owner:$owner,source:$source,name:$teacher})
                                  CREATE (t)-[:TEACHES {owner:$owner,source:$source,
                                    position:$position}]->(x))
                                FOREACH (ignore IN CASE WHEN $location='' THEN [] ELSE [1] END |
                                  MERGE (l:Location {owner:$owner,name:$location})
                                  CREATE (x)-[:MEETS_AT {owner:$owner,source:$source,
                                    position:$position}]->(l))
                                """, map).consume();
                    }
                }
                return null;
            });
        }
        if (event.domain().equals("document")) {
            try {
                search.post().uri("/kcb-documents/_delete_by_query?refresh=true")
                        .body(Map.of("query", Map.of("term", Map.of("doc.keyword", event.doc()))))
                        .retrieve().toBodilessEntity();
            } catch (HttpClientErrorException.NotFound ignored) {
            }
            if (!remove && source.state().equals("ready")) {
                for (ProjectionPiece piece : pieces(event)) {
                    search.put().uri("/kcb-documents/_doc/{id}", event.doc() + ":" + piece.position())
                            .body(Map.of("doc", event.doc(), "version", event.version(),
                                    "owner", source.owner(), "page", piece.page(),
                                    "position", piece.position(), "text", piece.text()))
                            .retrieve().toBodilessEntity();
                }
            }
        }
        checkpoints.upsert(event.domain(), event.doc(), event.version(), remove, event.id());
    }

    private TermSnapshot snapshot(String domain, String id, boolean lock) {
        if (domain.equals("term")) {
            try {
                ResponseEntity<TermSnapshot> response =
                        timetable.projectionSnapshot(Long.parseLong(id));
                return response.getStatusCode().is2xxSuccessful() ? response.getBody() : null;
            } catch (FeignException.NotFound e) {
                return null;
            }
        }
        KnowledgeDocEntity document = lock ? docs.snapshotForUpdate(id) : docs.snapshot(id);
        return document == null ? null
                : new TermSnapshot(document.getOwner(), document.getVersion(), document.getState());
    }

    private List<ProjectionPiece> pieces(ProjectionEvent event) {
        if (event.domain().equals("term")) {
            return timetable.projectionPieces(Long.parseLong(event.doc()), event.version());
        }
        List<ProjectionPiece> result = new ArrayList<>();
        for (KnowledgeChunkEntity chunk : chunks.select(event.doc(), event.version())) {
            String text = chunk.getText();
            result.add(new ProjectionPiece(chunk.getPosition(), chunk.getPage(), text,
                    field(text, "课程|课程名"), field(text, "教师|老师"), field(text, "地点|教室")));
        }
        return result;
    }

    private static String field(String text, String key) {
        var matcher = Pattern.compile("(?:" + key + ")[：:]\\s*([^，,；;\\s。]+)").matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static String normalized(String value) {
        return Normalizer.normalize(Objects.toString(value, ""), Normalizer.Form.NFKC).strip();
    }

    @Override
    public Map<String, Double> keywords(long owner, List<String> allowed, String question) {
        if (allowed.isEmpty()) {
            return Map.of();
        }
        var filters = List.of(Map.of("terms", Map.of("doc.keyword", allowed)),
                Map.of("term", Map.of("owner", owner)));
        var bool = Map.of("must", Map.of("match", Map.of("text", question)), "filter", filters);
        Map<String, Double> scores = new HashMap<>();
        try {
            var response = search.post().uri("/kcb-documents/_search")
                    .body(Map.of("size", 30, "query", Map.of("bool", bool)))
                    .retrieve().body(JsonNode.class);
            for (var hit : response.path("hits").path("hits")) {
                var source = hit.path("_source");
                String key = source.path("doc").asText() + ":" + source.path("version").asLong()
                        + ":" + source.path("position").asInt();
                scores.put(key, hit.path("_score").asDouble());
            }
        } catch (HttpClientErrorException.NotFound ignored) {
        }
        return scores;
    }

    @Override
    public List<GraphHit> related(long owner, String question) {
        List<GraphHit> result = new ArrayList<>();
        try (var session = neo.session()) {
            var names = session.run("MATCH (t:Teacher {owner:$owner}) "
                            + "WHERE $question CONTAINS t.name RETURN DISTINCT t.name AS name LIMIT 8",
                    Map.of("owner", owner, "question", question)).list();
            for (var node : names) {
                result.addAll(graph(owner, node.get("name").asString()));
            }
        }
        return result;
    }

    @Override
    public List<GraphHit> graph(long owner, String teacher) {
        List<GraphHit> hits = new ArrayList<>();
        try (var session = neo.session()) {
            var records = session.run("""
                    MATCH (t:Teacher {owner:$owner,name:$teacher})-[:TEACHES]->(x:Evidence)-[:MEETS_AT]->(l:Location)
                    RETURN x.source AS source,x.version AS version,x.position AS position,
                      x.page AS page,x.course AS course,l.name AS location
                    """, Map.of("owner", owner, "teacher", normalized(teacher))).list();
            for (var record : records) {
                String[] source = record.get("source").asString().split(":", 2);
                TermSnapshot current = snapshot(source[0], source[1], false);
                if (current == null || current.owner() != owner
                        || !current.state().equals("ready")
                        || current.version() != record.get("version").asLong()) {
                    continue;
                }
                hits.add(new GraphHit(source[1], source[0], current.version(),
                        record.get("position").asInt(), record.get("page").asInt(), teacher,
                        record.get("course").asString(), record.get("location").asString()));
            }
        }
        return hits;
    }

    @Override
    @Scheduled(fixedDelay = 5000)
    @XxlJob("publishProjectionEvents")
    public void publish() throws Exception {
        for (KnowledgeEventEntity event : events.unsent(100)) {
            var confirm = new CorrelationData(event.getId());
            rabbit.convertAndSend("", RabbitConfig.SOURCE_QUEUE,
                    json.writeValueAsString(Map.of("id", event.getId(), "domain", event.getDomain(),
                            "doc", event.getDoc(), "version", event.getVersion(),
                            "deleted", event.getDeleted())), confirm);
            var ack = confirm.getFuture().get(10, TimeUnit.SECONDS);
            if (!ack.isAck() || confirm.getReturned() != null) {
                throw new IllegalStateException("RabbitMQ 未确认投影事件 " + event.getId());
            }
            events.sent(event.getId());
        }
    }

    @Override
    @XxlJob("reconcileProjectionSources")
    public void reconcile() {
        for (ProjectionSource source : timetable.projectionSources()) {
            Long version = checkpoints.version("term", source.id());
            if (version == null || version < source.version()) {
                events.insertIgnore(UUID.randomUUID().toString(), source.id(), source.version(),
                        source.deleted(), "term");
            }
        }
        for (KnowledgeDocEntity document : docs.projectionSources()) {
            boolean deleted = "deleted".equals(document.getState());
            Long version = checkpoints.version("document", document.getId());
            if (version == null || version < document.getVersion()) {
                events.insertIgnore(UUID.randomUUID().toString(), document.getId(),
                        document.getVersion(), deleted, "document");
            }
        }
    }

    static boolean safeEquals(String expected, String provided) {
        return provided != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }
}