package cn.kcb.chat.service.impl;

import cn.kcb.chat.entity.ArchiveMapping;
import cn.kcb.chat.entity.ArchivePreview;
import cn.kcb.chat.entity.ArchiveRow;
import cn.kcb.chat.entity.ArchiveSummary;
import cn.kcb.chat.mapper.ArchiveMapper;
import cn.kcb.chat.service.ArchiveService;
import cn.kcb.common.feign.FileClient;
import com.mongodb.client.MongoClient;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.UpdateOptions;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.exists;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Filters.or;
import static com.mongodb.client.model.Projections.include;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;
import static com.mongodb.client.model.Updates.unset;

@Service
public class ArchiveServiceImpl implements ArchiveService {
    private final ArchiveMapper archives;
    private final MongoClient mongo;
    private final FileClient files;

    public ArchiveServiceImpl(ArchiveMapper archives, MongoClient mongo, FileClient files) {
        this.archives = archives;
        this.mongo = mongo;
        this.files = files;
    }

    @Override
    public Document owned(long owner, String id) {
        archives.indexes();
        Document result = archives.archives()
                .find(and(eq("_id", id), eq("owner", owner), ne("state", "deleted"))).first();
        if (result == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return result;
    }

    @Override
    public ArchivePreview open(long owner, String authorization, String fileId) throws Exception {
        ResponseEntity<byte[]> response = files.file(authorization, fileId);
        if (!String.valueOf(response.getHeaders().getContentType()).startsWith("text/csv")) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        byte[] bytes = Objects.requireNonNull(response.getBody());
        String id = owner + "-" + HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(bytes));
        var old = archives.archives().find(eq("_id", id)).first();
        boolean reused = old != null && !"deleted".equals(old.getString("state"));
        if (!reused) {
            String raw = new String(bytes, StandardCharsets.UTF_8);
            if (raw.startsWith("﻿")) {
                raw = raw.substring(1);
            }
            var document = new Document("owner", owner)
                    .append("raw", raw)
                    .append("state", "draft")
                    .append("fileId", fileId);
            archives.archives().updateOne(
                    and(eq("_id", id), or(eq("state", "deleted"), exists("state", false))),
                    new Document("$set", document), new UpdateOptions().upsert(true));
        }
        var document = owned(owner, id);
        return new ArchivePreview(id, reused, document.getString("state"),
                document.getList("headers", String.class, headers(document)), List.of());
    }

    private CSVParser csv(Document document) throws Exception {
        return CSVParser.parse(document.getString("raw"),
                CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get());
    }

    private List<String> headers(Document document) throws Exception {
        if (document.getString("raw") == null) {
            return List.of();
        }
        try (var reader = csv(document)) {
            return reader.getHeaderNames();
        }
    }

    private static Instant timestamp(String value, ZoneId zone) {
        try {
            return Instant.parse(value);
        } catch (DateTimeException ignored) {
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeException ignored) {
        }
        return LocalDateTime.parse(value.strip().replace(' ', 'T'),
                DateTimeFormatter.ISO_LOCAL_DATE_TIME).atZone(zone).toInstant();
    }

    private static ArchiveRow parse(CSVRecord record, ArchiveMapping mapping, ZoneId zone, long line) {
        if (!record.isConsistent()) {
            return new ArchiveRow(line, "", "", "", "", "", "字段数与表头不符");
        }
        String sender = record.get(mapping.sender());
        String time = record.get(mapping.time());
        String text = record.get(mapping.text());
        String name = mapping.aliases() == null ? sender
                : mapping.aliases().getOrDefault(sender, sender);
        try {
            return new ArchiveRow(line, sender, time, text, name,
                    timestamp(time, zone).toString(), "");
        } catch (DateTimeException e) {
            return new ArchiveRow(line, sender, time, text, name, "", "时间格式无效");
        }
    }

    @Override
    public ArchivePreview parse(long owner, String id, ArchiveMapping mapping, boolean confirm)
            throws Exception {
        var document = owned(owner, id);
        if ("ready".equals(document.getString("state"))) {
            return new ArchivePreview(id, true, "ready",
                    document.getList("headers", String.class), List.of());
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(mapping.zone());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未知时区");
        }
        List<ArchiveRow> rows = new ArrayList<>();
        List<String> headers;
        try (var csv = csv(document)) {
            headers = csv.getHeaderNames();
            if (!headers.containsAll(List.of(mapping.sender(), mapping.time(), mapping.text()))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "列映射无效");
            }
            long line = 2;
            for (var record : csv) {
                rows.add(parse(record, mapping, zone, line));
                line = csv.getCurrentLineNumber() + 1;
            }
        }
        if (!confirm || rows.stream().anyMatch(r -> !r.error().isEmpty())) {
            return new ArchivePreview(id, false, "draft", headers, rows);
        }
        try (var session = mongo.startSession()) {
            session.withTransaction(() -> {
                var locked = archives.archives().findOneAndUpdate(session,
                        and(eq("_id", id), eq("owner", owner), eq("state", "draft")),
                        combine(set("state", "ready"), set("headers", headers), unset("raw")));
                if (locked == null) {
                    owned(owner, id);
                    return null;
                }
                for (var row : rows) {
                    var entry = new Document("_id", id + ":" + row.line())
                            .append("archive", id)
                            .append("owner", owner)
                            .append("seq", row.line())
                            .append("sender", row.mapped())
                            .append("rawSender", row.sender())
                            .append("rawTime", row.time())
                            .append("text", row.text())
                            .append("time", row.instant())
                            .append("indexed", false);
                    archives.rows().replaceOne(session, eq("_id", entry.get("_id")), entry,
                            new ReplaceOptions().upsert(true));
                }
                return null;
            });
        }
        return new ArchivePreview(id, false, "ready", headers, List.of());
    }

    @Override
    public void delete(long owner, String id) {
        owned(owner, id);
        try (var session = mongo.startSession()) {
            session.withTransaction(() -> {
                archives.archives().updateOne(session, and(eq("_id", id), eq("owner", owner)),
                        combine(set("state", "deleted"), unset("raw")));
                archives.rows().updateMany(session, eq("archive", id),
                        combine(set("deleted", true), set("indexed", false)));
                return null;
            });
        }
    }

    @Override
    public List<ArchiveSummary> list(long owner) {
        archives.indexes();
        var items = archives.archives()
                .find(and(eq("owner", owner), ne("state", "deleted")))
                .projection(include("_id", "state", "fileId"))
                .into(new ArrayList<Document>());
        List<ArchiveSummary> result = new ArrayList<>();
        for (var item : items) {
            String indexState = null;
            if ("ready".equals(item.getString("state"))) {
                boolean pending = archives.rows().find(and(eq("archive", item.getString("_id")),
                        eq("indexed", false))).limit(1).first() != null;
                indexState = pending ? "索引中" : "可搜索";
            }
            result.add(new ArchiveSummary(item.getString("_id"), item.getString("state"),
                    item.getString("fileId"), indexState));
        }
        return result;
    }
}