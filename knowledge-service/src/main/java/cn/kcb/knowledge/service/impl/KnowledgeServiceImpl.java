package cn.kcb.knowledge.service.impl;

import cn.kcb.common.api.KnowledgeCitation;
import cn.kcb.common.api.KnowledgeDoc;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.api.KnowledgeSegment;
import cn.kcb.common.feign.FileClient;
import cn.kcb.knowledge.entity.KnowledgeChunkEntity;
import cn.kcb.knowledge.entity.KnowledgeDocEntity;
import cn.kcb.knowledge.entity.KnowledgeEventEntity;
import cn.kcb.knowledge.mapper.KnowledgeChunkMapper;
import cn.kcb.knowledge.mapper.KnowledgeDocMapper;
import cn.kcb.knowledge.mapper.KnowledgeEventMapper;
import cn.kcb.knowledge.service.KnowledgeService;
import cn.kcb.knowledge.service.ProjectionService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KnowledgeServiceImpl implements KnowledgeService {
    private final KnowledgeDocMapper docs;
    private final KnowledgeChunkMapper chunks;
    private final KnowledgeEventMapper events;
    private final ObjectProvider<ProjectionService> projections;
    private final FileClient files;
    private final TransactionTemplate transactions;
    private final ObjectMapper json;
    private final RestClient agent;
    private final boolean vectors;

    public KnowledgeServiceImpl(KnowledgeDocMapper docs, KnowledgeChunkMapper chunks,
                                KnowledgeEventMapper events, ObjectProvider<ProjectionService> projections,
                                FileClient files, TransactionTemplate transactions, ObjectMapper json,
                                @Qualifier("agentRestClient") RestClient agent,
                                @Value("${kcb.vectors:false}") boolean vectors) {
        this.docs = docs;
        this.chunks = chunks;
        this.events = events;
        this.projections = projections;
        this.files = files;
        this.transactions = transactions;
        this.json = json;
        this.agent = agent;
        this.vectors = vectors;
    }

    @Override
    public List<KnowledgeDoc> list(long owner) {
        return docs.listByOwner(owner).stream()
                .map(d -> new KnowledgeDoc(d.getId(), d.getFileId(), d.getName(), d.getVersion(),
                        d.getState(), d.getError()))
                .toList();
    }

    private KnowledgeDocEntity doc(long owner, String id) {
        KnowledgeDocEntity document = docs.find(owner, id);
        if (document == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return document;
    }

    private void event(String id, long version, boolean deleted) {
        KnowledgeEventEntity event = new KnowledgeEventEntity();
        event.setId(UUID.randomUUID().toString());
        event.setDoc(id);
        event.setVersion(version);
        event.setDeleted(deleted);
        event.setSent(false);
        event.setDomain("document");
        events.insert(event);
    }

    @Override
    public String save(long owner, String authorization, String existing, String fileId) {
        ResponseEntity<byte[]> response = files.file(authorization, fileId);
        String mediaType = String.valueOf(response.getHeaders().getContentType());
        if (!Set.of("text/plain", "application/pdf").contains(mediaType)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        String name = filename(response);
        byte[] payload = Objects.requireNonNull(response.getBody());
        String id = existing == null ? UUID.randomUUID().toString() : existing;
        return transactions.execute(status -> {
            if (existing == null) {
                KnowledgeDocEntity document = new KnowledgeDocEntity();
                document.setId(id);
                document.setOwner(owner);
                document.setFileId(fileId);
                document.setName(name);
                document.setVersion(1L);
                document.setState("queued");
                document.setPayload(payload);
                document.setMediaType(mediaType);
                docs.insert(document);
            } else {
                KnowledgeDocEntity before = doc(owner, id);
                int changed = docs.update(null, new LambdaUpdateWrapper<KnowledgeDocEntity>()
                        .eq(KnowledgeDocEntity::getId, id)
                        .eq(KnowledgeDocEntity::getOwner, owner)
                        .ne(KnowledgeDocEntity::getState, "deleted")
                        .set(KnowledgeDocEntity::getFileId, fileId)
                        .set(KnowledgeDocEntity::getName, name)
                        .setSql("version=version+1")
                        .set(KnowledgeDocEntity::getState, "queued")
                        .set(KnowledgeDocEntity::getPayload, payload)
                        .set(KnowledgeDocEntity::getMediaType, mediaType)
                        .set(KnowledgeDocEntity::getClaimed, null)
                        .set(KnowledgeDocEntity::getError, null));
                if (changed == 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT);
                }
                chunks.deleteByDoc(id);
                event(id, before.getVersion(), true);
            }
            return id;
        });
    }

    @Override
    @Transactional
    public void delete(long owner, String id) {
        if (docs.delete(owner, id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        chunks.deleteByDoc(id);
        event(id, docs.version(id), true);
    }

    @Scheduled(fixedDelay = 5000)
    void work() {
        KnowledgeDocEntity job = transactions.execute(status -> {
            KnowledgeDocEntity candidate = docs.work();
            if (candidate != null) {
                docs.claim(candidate.getId());
            }
            return candidate;
        });
        if (job == null) {
            return;
        }
        try {
            var form = new LinkedMultiValueMap<String, Object>();
            var headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(job.getMediaType()));
            headers.setContentDispositionFormData("file", "source");
            form.add("file", new HttpEntity<>(new ByteArrayResource(job.getPayload()), headers));
            JsonNode blocks = agent.post().uri("/documents/parse")
                    .contentType(MediaType.MULTIPART_FORM_DATA).body(form)
                    .retrieve().body(JsonNode.class);
            if (blocks == null || blocks.isEmpty()) {
                throw new IllegalArgumentException("未提取到文本");
            }
            docs.indexing(job.getId(), job.getVersion());
            List<KnowledgeSegment> parts = new ArrayList<>();
            for (var block : blocks) {
                var text = block.path("text").asText();
                for (int i = 0; i < text.length(); i += 1000) {
                    String part = text.substring(i, Math.min(i + 1000, text.length()));
                    parts.add(new KnowledgeSegment(job.getId(), job.getVersion(),
                            block.path("page").asInt(1), parts.size() + 1, part, null));
                }
            }
            List<String> encoded = new ArrayList<>();
            if (vectors) {
                for (int i = 0; i < parts.size(); i += 32) {
                    var batch = parts.subList(i, Math.min(i + 32, parts.size()));
                    JsonNode matrix = embed(batch.stream().map(KnowledgeSegment::text).toList());
                    if (matrix.size() != batch.size()) {
                        throw new IllegalStateException("向量数量不符");
                    }
                    matrix.forEach(v -> encoded.add(v.toString()));
                }
            }
            transactions.executeWithoutResult(status -> {
                if (docs.ready(job.getId(), job.getVersion()) == 0) {
                    return;
                }
                for (int i = 0; i < parts.size(); i++) {
                    KnowledgeSegment segment = parts.get(i);
                    KnowledgeChunkEntity chunk = new KnowledgeChunkEntity();
                    chunk.setDoc(segment.doc());
                    chunk.setVersion(segment.version());
                    chunk.setPosition(segment.position());
                    chunk.setPage(segment.page());
                    chunk.setText(segment.text());
                    chunk.setVector(vectors ? encoded.get(i) : null);
                    chunks.insert(chunk);
                }
                event(job.getId(), job.getVersion(), false);
            });
        } catch (Exception e) {
            docs.failed(job.getId(), job.getVersion(),
                    "解析或索引失败：" + e.getClass().getSimpleName());
        }
    }

    private JsonNode embed(List<String> texts) {
        return agent.post().uri("/embeddings").body(Map.of("texts", texts))
                .retrieve().body(JsonNode.class);
    }

    private static Set<String> terms(String value) {
        Set<String> terms = new HashSet<>();
        for (String token : value.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (token.isBlank()) {
                continue;
            }
            terms.add(token);
            for (int i = 0; i + 1 < token.length(); i++) {
                terms.add(token.substring(i, i + 2));
            }
        }
        return terms;
    }

    private double cosine(JsonNode a, JsonNode b) {
        if (a == null || b == null || a.size() != b.size()) {
            return 0;
        }
        double dot = 0;
        double aa = 0;
        double bb = 0;
        for (int i = 0; i < a.size(); i++) {
            double x = a.get(i).asDouble();
            double y = b.get(i).asDouble();
            dot += x * y;
            aa += x * x;
            bb += y * y;
        }
        return aa * bb == 0 ? 0 : dot / Math.sqrt(aa * bb);
    }

    @Override
    public List<KnowledgeCitation> find(long owner, KnowledgeFind find) {
        if (find.documents() == null || find.documents().isEmpty()
                || find.query() == null || find.query().isBlank()) {
            return List.of();
        }
        String phrase = find.query();
        if (find.hyde()) {
            phrase = agent.post().uri("/hyde").body(Map.of("texts", List.of(phrase)))
                    .retrieve().body(JsonNode.class).path("text").asText();
        }
        Set<String> words = terms(phrase);
        JsonNode vector = vectors ? embed(List.of(phrase)).get(0) : null;
        List<String> approved = list(owner).stream()
                .filter(d -> d.state().equals("ready") && find.documents().contains(d.id()))
                .map(KnowledgeDoc::id).toList();
        ProjectionService projection = projections.getIfAvailable();
        Map<String, Double> indexed = projection == null ? Map.of()
                : projection.keywords(owner, approved, phrase);
        List<KnowledgeCitation> hits = new ArrayList<>();
        for (String id : new LinkedHashSet<>(find.documents())) {
            KnowledgeDocEntity document = doc(owner, id);
            if (!document.getState().equals("ready")) {
                continue;
            }
            for (KnowledgeChunkEntity segment : chunks.select(id, document.getVersion())) {
                long matched = words.stream()
                        .filter(w -> segment.getText().toLowerCase(Locale.ROOT).contains(w)).count();
                double semantic = 0;
                try {
                    if (vector != null && segment.getVector() != null) {
                        semantic = cosine(vector, json.readTree(segment.getVector()));
                    }
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                double keyword = indexed.getOrDefault(
                        id + ":" + segment.getVersion() + ":" + segment.getPosition(), 0.0);
                if (keyword == 0 && matched == 0 && semantic < 0.45) {
                    continue;
                }
                hits.add(new KnowledgeCitation(id, segment.getVersion(), segment.getPage(),
                        segment.getPosition(), segment.getText(),
                        document.getName() + " 第 " + segment.getPage() + " 页"
                                + (matched > 0 ? "含查询词" : "语义匹配"),
                        matched + semantic + Math.log1p(keyword)));
            }
        }
        if (find.graph() && projection != null) {
            for (var path : projection.related(owner, find.query())) {
                if (!path.domain().equals("document") || !find.documents().contains(path.source())) {
                    continue;
                }
                var item = citation(owner, path.source(), path.version(), path.position());
                hits.removeIf(h -> h.doc().equals(item.doc()) && h.position() == item.position());
                hits.add(new KnowledgeCitation(item.doc(), item.version(), item.page(),
                        item.position(), item.text(),
                        path.teacher() + " → " + path.course() + " → " + path.location(),
                        words.size() + 1));
            }
        }
        return hits.stream().sorted(Comparator.comparingDouble(KnowledgeCitation::score).reversed())
                .limit(5).toList();
    }

    @Override
    public KnowledgeSegment citation(long owner, String id, long version, int position) {
        KnowledgeDocEntity document = doc(owner, id);
        if (!"ready".equals(document.getState()) || document.getVersion() != version) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        KnowledgeChunkEntity chunk = chunks.select(id, version).stream()
                .filter(c -> c.getPosition() == position).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new KnowledgeSegment(chunk.getDoc(), chunk.getVersion(), chunk.getPage(),
                chunk.getPosition(), chunk.getText(), null);
    }

    private static String filename(ResponseEntity<byte[]> response) {
        String header = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        if (header == null) {
            return "source";
        }
        try {
            String name = ContentDisposition.parse(header).getFilename();
            return name == null ? "source" : name;
        } catch (Exception e) {
            return "source";
        }
    }
}