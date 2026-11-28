package cn.kcb.assistant.service.impl;

import cn.kcb.assistant.dto.Anchor;
import cn.kcb.assistant.dto.AssistantStart;
import cn.kcb.assistant.dto.Branch;
import cn.kcb.assistant.dto.Evidence;
import cn.kcb.assistant.dto.Event;
import cn.kcb.assistant.dto.FileContent;
import cn.kcb.assistant.dto.History;
import cn.kcb.assistant.dto.Reference;
import cn.kcb.assistant.dto.Room;
import cn.kcb.assistant.dto.Run;
import cn.kcb.assistant.entity.AiBranchEntity;
import cn.kcb.assistant.entity.AiMessageEntity;
import cn.kcb.assistant.entity.AiRoomEntity;
import cn.kcb.assistant.entity.AiRunEntity;
import cn.kcb.assistant.mapper.AiBranchMapper;
import cn.kcb.assistant.mapper.AiEventMapper;
import cn.kcb.assistant.mapper.AiMessageMapper;
import cn.kcb.assistant.mapper.AiRoomMapper;
import cn.kcb.assistant.mapper.AiRunMapper;
import cn.kcb.assistant.mapper.AiUsageMapper;
import cn.kcb.assistant.service.AssistantService;
import cn.kcb.common.api.KnowledgeFind;
import cn.kcb.common.feign.ChatClient;
import cn.kcb.common.feign.FileClient;
import cn.kcb.common.feign.KnowledgeClient;
import cn.kcb.common.feign.SocialClient;
import cn.kcb.common.feign.TimetableClient;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssistantServiceImpl implements AssistantService {
    private final AiRoomMapper rooms;
    private final AiBranchMapper branches;
    private final AiMessageMapper messages;
    private final AiRunMapper runs;
    private final AiEventMapper events;
    private final AiUsageMapper usage;
    private final TransactionTemplate transactions;
    private final ObjectMapper json;
    private final FileClient files;
    private final TimetableClient timetable;
    private final SocialClient social;
    private final ChatClient chat;
    private final KnowledgeClient knowledge;
    private final RestClient agent;
    private final int quota;
    private final ExecutorService workers = new ThreadPoolExecutor(2, 4, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(16));

    public AssistantServiceImpl(AiRoomMapper rooms, AiBranchMapper branches,
                                AiMessageMapper messages, AiRunMapper runs, AiEventMapper events,
                                AiUsageMapper usage, TransactionTemplate transactions,
                                ObjectMapper json, FileClient files, TimetableClient timetable,
                                SocialClient social, ChatClient chat, KnowledgeClient knowledge,
                                @Qualifier("agentRestClient") RestClient agent,
                                @Value("${kcb.ai-daily-limit:30}") int quota) {
        this.rooms = rooms;
        this.branches = branches;
        this.messages = messages;
        this.runs = runs;
        this.events = events;
        this.usage = usage;
        this.transactions = transactions;
        this.json = json;
        this.files = files;
        this.timetable = timetable;
        this.social = social;
        this.chat = chat;
        this.knowledge = knowledge;
        this.agent = agent;
        this.quota = quota;
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public List<Room> rooms(long owner) {
        return rooms.selectList(new LambdaQueryWrapper<AiRoomEntity>()
                        .eq(AiRoomEntity::getOwner, owner)
                        .orderByDesc(AiRoomEntity::getCreated))
                .stream().map(r -> new Room(r.getId(), r.getTitle())).toList();
    }

    @Override
    public Branch room(long owner, String title) {
        if (title == null || title.isBlank() || title.length() > 120) {
            throw bad("请填写会话标题");
        }
        return transactions.execute(status -> {
            String room = id();
            String branch = id();
            AiRoomEntity roomEntity = new AiRoomEntity();
            roomEntity.setId(room);
            roomEntity.setOwner(owner);
            roomEntity.setTitle(title);
            rooms.insert(roomEntity);
            AiBranchEntity branchEntity = new AiBranchEntity();
            branchEntity.setId(branch);
            branchEntity.setRoom(room);
            branches.insert(branchEntity);
            return new Branch(branch, room, null, null);
        });
    }

    private void roomOwner(long owner, String room) {
        if (rooms.owned(room, owner) == 0) {
            throw missing();
        }
    }

    @Override
    public List<Branch> branches(long owner, String room) {
        roomOwner(owner, room);
        return branches.branches(room).stream().map(this::branch).toList();
    }

    @Override
    public Branch branch(long owner, String room, String anchor) {
        roomOwner(owner, room);
        if (messages.exists(room, anchor) != 1) {
            throw missing();
        }
        String branch = id();
        AiBranchEntity entity = new AiBranchEntity();
        entity.setId(branch);
        entity.setRoom(room);
        entity.setHead(anchor);
        branches.insert(entity);
        return new Branch(branch, room, anchor, null);
    }

    private AiBranchEntity getEntity(long owner, String id, boolean lock) {
        AiBranchEntity entity = lock ? branches.getForUpdate(owner, id) : branches.get(owner, id);
        if (entity == null) {
            throw missing();
        }
        return entity;
    }

    private Branch get(long owner, String id, boolean lock) {
        return branch(getEntity(owner, id, lock));
    }

    private Branch branch(AiBranchEntity entity) {
        return new Branch(entity.getId(), entity.getRoom(), entity.getHead(), entity.getRunning());
    }

    private List<AiMessageEntity> chain(String room, String head) {
        List<AiMessageEntity> list = new ArrayList<>();
        while (head != null) {
            AiMessageEntity message = messages.find(room, head);
            if (message == null) {
                throw missing();
            }
            list.add(message);
            head = message.getParent();
        }
        Collections.reverse(list);
        return list;
    }

    @Override
    public List<History> history(long owner, String branch) {
        var entity = get(owner, branch, false);
        return chain(entity.room(), entity.head()).stream()
                .map(m -> new History(m.getId(), m.getParent(), m.getRole(), m.getContent(),
                        m.getAttachment(), m.getSources() != null && !m.getSources().equals("{}")))
                .toList();
    }

    private AiMessageEntity ownedMessage(long owner, String id) {
        AiMessageEntity message = messages.owned(owner, id);
        if (message == null) {
            throw missing();
        }
        return message;
    }

    @Override
    public List<Reference> references(long owner, String id) throws Exception {
        var message = ownedMessage(owner, id);
        if (message.getSources() == null) {
            return List.of();
        }
        var sources = json.readTree(message.getSources());
        List<Reference> refs = new ArrayList<>();
        for (String domain : List.of("docs", "chat")) {
            var items = sources.path(domain);
            for (int i = 0; i < items.size(); i++) {
                var item = items.get(i);
                String label = domain.equals("docs")
                        ? "文档 · 第 " + item.path("page").asInt() + " 页 · 段 "
                        + item.path("position").asInt()
                        : "消息 · #" + item.path("seq").asLong();
                refs.add(new Reference(domain, i, label));
            }
        }
        if (sources.path("schedule").isObject()) {
            refs.add(new Reference("schedule", 0, "查看该周课表"));
        }
        if (sources.path("availability").isObject()) {
            refs.add(new Reference("availability", 0, "查看当前授权下的共同空档"));
        }
        return refs;
    }

    @Override
    public Evidence resolve(long owner, String id, String domain, int index) throws Exception {
        var message = ownedMessage(owner, id);
        if (message.getSources() == null) {
            throw missing();
        }
        var stored = json.readTree(message.getSources()).path(domain);
        if (stored.isMissingNode() || index < 0) {
            throw missing();
        }
        if (domain.equals("docs") || domain.equals("chat")) {
            if (!stored.isArray() || index >= stored.size()) {
                throw missing();
            }
            var item = stored.get(index);
            if (domain.equals("docs")) {
                var segment = knowledge.citation(owner, item.path("doc").asText(),
                        item.path("version").asLong(), item.path("position").asInt());
                return new Evidence("第 " + segment.page() + " 页 · 段 " + segment.position(),
                        List.of(segment.text()));
            }
            var rows = chat.context(owner, item.path("source").asText(),
                    item.path("scope").asText(), item.path("seq").asLong());
            if (rows.stream().noneMatch(r -> r.seq() == item.path("seq").asLong())) {
                throw missing();
            }
            return new Evidence("消息上下文", rows.stream()
                    .map(r -> "#" + r.seq() + " · " + r.sender() + " · " + r.time() + " " + r.text())
                    .toList());
        }
        if (index != 0) {
            throw missing();
        }
        String selected = runs.selected(owner, id);
        if (selected == null) {
            throw missing();
        }
        AssistantStart input = json.readValue(selected, AssistantStart.class);
        if (domain.equals("schedule") && input.termId() != null) {
            var week = timetable.week(owner, input.termId(),
                    LocalDate.parse(stored.path("monday").asText()));
            return new Evidence(week.term().name() + " · " + week.monday(),
                    week.lessons().stream().map(l -> l.date() + " " + l.startTime() + "–"
                            + l.endTime() + " " + l.course() + " " + l.location()).toList());
        }
        if (domain.equals("availability") && input.availability() != null) {
            var match = social.match(owner, input.availability());
            if (!match.covered()) {
                return new Evidence("覆盖不足", List.of("缺失成员 " + match.missing()));
            }
            var zone = java.time.ZoneId.of(input.availability().zone());
            return new Evidence("共同空档 · " + zone, match.free().isEmpty()
                    ? List.of("当前窗口内无共同空档")
                    : match.free().stream().map(g -> g.start().atZone(zone).toLocalDateTime()
                            + " – " + g.end().atZone(zone).toLocalTime()).toList());
        }
        throw missing();
    }

    private FileContent image(String authorization, String fileId) {
        ResponseEntity<byte[]> response = files.file(authorization, fileId);
        String type = String.valueOf(response.getHeaders().getContentType());
        if (!type.startsWith("image/")) {
            throw bad("附件需要图片");
        }
        return new FileContent(Objects.requireNonNull(response.getBody()), type, "");
    }

    @Override
    public String start(long owner, String authorization, AssistantStart start) {
        if (start.text() == null || start.text().isBlank() || start.text().length() > 12000) {
            throw bad("问题为空或过长");
        }
        if (start.image() != null) {
            image(authorization, start.image());
        }
        String run = id();
        String question = id();
        String room = transactions.execute(status -> {
            var branch = getEntity(owner, start.branch(), true);
            if (branch.getRunning() != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "分支正在生成回答");
            }
            usage.increment(owner);
            Integer count = usage.runs(owner);
            if (count != null && count > quota) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "今日用量已达上限");
            }
            AiMessageEntity user = new AiMessageEntity();
            user.setId(question);
            user.setRoom(branch.getRoom());
            user.setParent(branch.getHead());
            user.setRole("user");
            user.setContent(start.text());
            user.setAttachment(start.image());
            messages.insert(user);
            AiRunEntity runEntity = new AiRunEntity();
            runEntity.setId(run);
            runEntity.setBranch(start.branch());
            runEntity.setOwner(owner);
            runEntity.setState("running");
            runEntity.setSelected(encode(start));
            runEntity.setQuestion(question);
            runs.insert(runEntity);
            branches.update(null, new LambdaUpdateWrapper<AiBranchEntity>()
                    .eq(AiBranchEntity::getId, start.branch())
                    .set(AiBranchEntity::getHead, question)
                    .set(AiBranchEntity::getRunning, run));
            return branch.getRoom();
        });
        try {
            workers.execute(() -> execute(owner, authorization, room, question, run, start));
        } catch (RejectedExecutionException e) {
            fail(run, "助手繁忙，请稍后重试");
        }
        return run;
    }

    private void execute(long owner, String authorization, String room, String question,
                         String run, AssistantStart start) {
        try {
            Map<String, Object> sources = new LinkedHashMap<>();
            Map<String, Boolean> tools = new HashMap<>();
            if (start.availability() != null) {
                tools.put("availability", true);
            }
            if (start.termId() != null) {
                tools.put("schedule", true);
            }
            if (start.chat() != null) {
                tools.put("chat", true);
            }
            if (start.documents() != null && !start.documents().isEmpty()) {
                tools.put("docs", true);
            }
            List<Object> turns = new ArrayList<>();
            for (var message : chain(room, question)) {
                Object content = message.getContent();
                if (message.getAttachment() != null) {
                    var file = image(authorization, message.getAttachment());
                    content = List.of(
                            Map.of("type", "text", "text", message.getContent()),
                            Map.of("type", "image_url", "image_url", Map.of("url",
                                    "data:" + file.type() + ";base64,"
                                            + Base64.getEncoder().encodeToString(file.bytes()))));
                }
                turns.add(Map.of("role", message.getRole(), "content", content));
            }
            StringBuilder answer = new StringBuilder();
            String checkpoint = agent.post().uri("/runs")
                    .body(Map.of("runId", run, "messages", turns, "sources", tools,
                            "remoteTools", true))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new IOException("推理服务出错");
                        }
                        try (var reader = new BufferedReader(new InputStreamReader(
                                response.getBody(), StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                var node = json.readTree(line);
                                String type = node.path("type").asText();
                                if (type.equals("evidence")) {
                                    node.path("sources").fields().forEachRemaining(
                                            field -> sources.put(field.getKey(), field.getValue()));
                                    continue;
                                }
                                if (type.equals("complete")) {
                                    return node.path("checkpoint").asText();
                                }
                                if (type.equals("delta")) {
                                    answer.append(node.path("text").asText());
                                }
                                event(run, type, line);
                            }
                        }
                        throw new IOException("推理流提前结束");
                    });
            transactions.executeWithoutResult(status -> {
                var branch = getEntity(owner, start.branch(), true);
                if (!run.equals(branch.getRunning())) {
                    return;
                }
                String message = id();
                AiMessageEntity assistant = new AiMessageEntity();
                assistant.setId(message);
                assistant.setRoom(room);
                assistant.setParent(question);
                assistant.setRole("assistant");
                assistant.setContent(answer.toString());
                assistant.setCheckpoint(checkpoint);
                assistant.setSources(encode(sources));
                messages.insert(assistant);
                branches.update(null, new LambdaUpdateWrapper<AiBranchEntity>()
                        .eq(AiBranchEntity::getId, start.branch())
                        .set(AiBranchEntity::getHead, message)
                        .set(AiBranchEntity::getRunning, null));
                runs.complete(run, message);
                event(run, "complete", encode(Map.of("message", message)));
            });
        } catch (Exception e) {
            fail(run, "推理失败：" + e.getClass().getSimpleName());
        }
    }

    @Override
    public Object tool(String run, String domain) throws Exception {
        AiRunEntity scope = runs.scope(run);
        if (scope == null) {
            throw missing();
        }
        AssistantStart start = json.readValue(scope.getSelected(), AssistantStart.class);
        long owner = scope.getOwner();
        return switch (domain) {
            case "availability" -> {
                if (start.availability() == null) {
                    throw missing();
                }
                yield social.match(owner, start.availability());
            }
            case "schedule" -> {
                if (start.termId() == null) {
                    throw missing();
                }
                yield timetable.week(owner, start.termId(), start.weekOf());
            }
            case "chat" -> {
                if (start.chat() == null) {
                    throw missing();
                }
                yield chat.search(owner, start.chat()).stream().limit(5).toList();
            }
            case "docs" -> {
                if (start.documents() == null) {
                    throw missing();
                }
                yield knowledge.find(owner, new KnowledgeFind(start.text(), start.documents(),
                        start.hyde(), start.graph()));
            }
            default -> throw missing();
        };
    }

    private void event(String run, String type, String data) {
        transactions.executeWithoutResult(status -> {
            runs.lock(run);
            long seq = events.nextSeq(run);
            events.insert(run, seq, type, data);
            runs.touch(run);
        });
    }

    private void fail(String run, String reason) {
        transactions.executeWithoutResult(status -> {
            if (runs.fail(run, reason) == 0) {
                return;
            }
            branches.clearRunning(run);
            event(run, "failed", encode(Map.of("reason", reason)));
        });
    }

    @Scheduled(fixedDelay = 60000)
    void expire() {
        for (String id : runs.expired()) {
            fail(id, "执行中断");
        }
        events.purgeEvents();
    }

    @Override
    public Run run(long owner, String id) {
        AiRunEntity entity = runs.find(owner, id);
        if (entity == null) {
            throw missing();
        }
        return new Run(entity.getId(), entity.getBranch(), entity.getState(),
                entity.getAnswer(), entity.getError());
    }

    @Override
    public List<Event> events(String run, long after) {
        return events.events(run, after).stream()
                .map(e -> new Event(e.getSeq(), e.getType(), e.getBody(), e.getTime()))
                .toList();
    }

    @PreDestroy
    void shutdown() {
        workers.shutdownNow();
    }
}