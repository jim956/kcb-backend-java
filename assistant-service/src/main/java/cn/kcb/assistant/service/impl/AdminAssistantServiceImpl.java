package cn.kcb.assistant.service.impl;

import cn.kcb.assistant.entity.AiBranchEntity;
import cn.kcb.assistant.entity.AiEventEntity;
import cn.kcb.assistant.entity.AiMessageEntity;
import cn.kcb.assistant.entity.AiRoomEntity;
import cn.kcb.assistant.entity.AiRunEntity;
import cn.kcb.assistant.entity.AiUsageEntity;
import cn.kcb.assistant.mapper.AiBranchMapper;
import cn.kcb.assistant.mapper.AiEventMapper;
import cn.kcb.assistant.mapper.AiMessageMapper;
import cn.kcb.assistant.mapper.AiRoomMapper;
import cn.kcb.assistant.mapper.AiRunMapper;
import cn.kcb.assistant.mapper.AiUsageMapper;
import cn.kcb.assistant.service.AdminAssistantService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.time.LocalDate;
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
public class AdminAssistantServiceImpl implements AdminAssistantService {
    private static final int MAX_PAGE = 500;
    private final AiRoomMapper rooms;
    private final AiBranchMapper branches;
    private final AiMessageMapper messages;
    private final AiRunMapper runs;
    private final AiEventMapper events;
    private final AiUsageMapper usage;

    @Override
    public List<Map<String, Object>> rooms(Long owner, String query, int offset, int limit) {
        String keyword = query == null ? "" : query.strip();
        List<Map<String, Object>> rows = rooms.selectMaps(new QueryWrapper<AiRoomEntity>()
                .select("id", "owner", "title", "created")
                .eq(owner != null, "owner", owner)
                .like(!keyword.isEmpty(), "title", keyword)
                .orderByDesc("created")
                .last("LIMIT " + page(limit) + " OFFSET " + Math.max(0, offset)));
        return rows.stream().map(this::roomView).toList();
    }

    @Override
    public List<Map<String, Object>> exportRooms(Long owner) {
        List<Map<String, Object>> rows = rooms.selectMaps(new QueryWrapper<AiRoomEntity>()
                .select("id", "owner", "title", "created")
                .eq(owner != null, "owner", owner)
                .orderByAsc("id")
                .last("LIMIT 10000"));
        return rows.stream().map(this::roomView).toList();
    }

    @Override
    public Map<String, Object> room(String id) {
        AiRoomEntity room = requiredRoom(id);
        Map<String, Object> view = roomView(room);
        view.put("branches", branches(id));
        view.put("messageCount", messages.selectCount(new QueryWrapper<AiMessageEntity>()
                .eq("room", id)));
        view.put("runCount", runs.selectCount(new QueryWrapper<AiRunEntity>()
                .apply("branch IN (SELECT id FROM ai_branch WHERE room = {0})", id)));
        return view;
    }

    @Override
    public List<Map<String, Object>> messages(String room, int limit) {
        requiredRoom(room);
        List<AiMessageEntity> rows = messages.selectList(new QueryWrapper<AiMessageEntity>()
                .eq("room", room)
                .orderByAsc("id")
                .last("LIMIT " + page(limit)));
        return rows.stream().map(this::messageView).toList();
    }

    @Override
    public List<Map<String, Object>> branches(String room) {
        requiredRoom(room);
        return branches.selectList(new QueryWrapper<AiBranchEntity>()
                        .eq("room", room)
                        .orderByAsc("id"))
                .stream().map(this::branchView).toList();
    }

    @Override
    @Transactional
    public void deleteRoom(String id) {
        requiredRoom(id);
        if (runs.runningInRoom(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "仍有运行中的 AI 任务，请先取消");
        }
        List<String> branchIds = branches.selectList(new QueryWrapper<AiBranchEntity>()
                        .select("id").eq("room", id))
                .stream().map(AiBranchEntity::getId).toList();
        if (!branchIds.isEmpty()) {
            List<Object> runIds = runs.selectObjs(new QueryWrapper<AiRunEntity>()
                    .select("id").in("branch", branchIds));
            if (!runIds.isEmpty()) {
                events.delete(new QueryWrapper<AiEventEntity>().in("run_id", runIds));
            }
            runs.delete(new QueryWrapper<AiRunEntity>().in("branch", branchIds));
            branches.delete(new QueryWrapper<AiBranchEntity>().in("id", branchIds));
        }
        messages.delete(new QueryWrapper<AiMessageEntity>().eq("room", id));
        rooms.deleteById(id);
    }

    @Override
    @Transactional
    public Map<String, Object> batchDeleteRooms(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw bad("请选择会话");
        }
        if (ids.size() > 200) {
            throw bad("单次最多删除 200 个会话");
        }
        List<String> deleted = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (String id : ids) {
            if (id == null || id.isBlank() || rooms.selectById(id) == null) {
                skipped.add(Map.of("id", Objects.toString(id, ""), "reason", "会话不存在"));
                continue;
            }
            deleteRoom(id);
            deleted.add(id);
        }
        return Map.of("deleted", deleted, "skipped", skipped);
    }

    @Override
    public List<Map<String, Object>> runs(Long owner, String state, int offset, int limit) {
        List<Map<String, Object>> rows = runs.selectMaps(new QueryWrapper<AiRunEntity>()
                .select("id", "branch", "owner", "state", "question", "answer", "error",
                        "created", "updated")
                .eq(owner != null, "owner", owner)
                .eq(state != null && !state.isBlank(), "state", state)
                .orderByDesc("created")
                .last("LIMIT " + page(limit) + " OFFSET " + Math.max(0, offset)));
        return rows.stream().map(this::runView).toList();
    }

    @Override
    @Transactional
    public void cancelRun(String id) {
        if (id == null || runs.selectById(id) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "运行记录不存在");
        }
        if (runs.cancel(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "仅运行中的任务可取消");
        }
        branches.clearRunning(id);
    }

    @Override
    public List<Map<String, Object>> exportRuns(Long owner) {
        List<Map<String, Object>> rows = runs.selectMaps(new QueryWrapper<AiRunEntity>()
                .select("id", "branch", "owner", "state", "question", "answer", "error",
                        "created", "updated")
                .eq(owner != null, "owner", owner)
                .orderByAsc("id")
                .last("LIMIT 10000"));
        return rows.stream().map(this::runView).toList();
    }

    @Override
    public List<Map<String, Object>> usage(Long owner, LocalDate day, int offset, int limit) {
        return usage.selectMaps(new QueryWrapper<AiUsageEntity>()
                .select("owner", "day", "runs")
                .eq(owner != null, "owner", owner)
                .eq(day != null, "day", day)
                .orderByDesc("day")
                .orderByAsc("owner")
                .last("LIMIT " + page(limit) + " OFFSET " + Math.max(0, offset)));
    }

    @Override
    public Map<String, Object> usageSummary(Long owner) {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> total = usage.selectMaps(new QueryWrapper<AiUsageEntity>()
                .select("COALESCE(SUM(runs),0) AS runs")
                .eq(owner != null, "owner", owner)).get(0);
        Map<String, Object> today = usage.selectMaps(new QueryWrapper<AiUsageEntity>()
                .select("COALESCE(SUM(runs),0) AS runs")
                .eq(owner != null, "owner", owner)
                .eq("day", LocalDate.now())).get(0);
        result.put("runs", ((Number) total.get("runs")).longValue());
        result.put("todayRuns", ((Number) today.get("runs")).longValue());
        return result;
    }

    @Override
    public List<Map<String, Object>> exportUsage(Long owner) {
        return usage.selectMaps(new QueryWrapper<AiUsageEntity>()
                .select("owner", "day", "runs")
                .eq(owner != null, "owner", owner)
                .orderByAsc("owner")
                .orderByAsc("day")
                .last("LIMIT 10000"));
    }

    private AiRoomEntity requiredRoom(String id) {
        AiRoomEntity room = id == null ? null : rooms.selectById(id);
        if (room == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AI 会话不存在");
        }
        return room;
    }

    private Map<String, Object> roomView(Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.get("id"));
        view.put("owner", row.get("owner"));
        view.put("title", row.get("title"));
        view.put("created", row.get("created"));
        return view;
    }

    private Map<String, Object> roomView(AiRoomEntity room) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", room.getId());
        view.put("owner", room.getOwner());
        view.put("title", room.getTitle());
        view.put("created", room.getCreated());
        return view;
    }

    private Map<String, Object> branchView(AiBranchEntity branch) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", branch.getId());
        view.put("room", branch.getRoom());
        view.put("head", branch.getHead());
        view.put("running", branch.getRunning());
        return view;
    }

    private Map<String, Object> messageView(AiMessageEntity message) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", message.getId());
        view.put("room", message.getRoom());
        view.put("parent", message.getParent());
        view.put("role", message.getRole());
        view.put("content", message.getContent());
        view.put("attachment", message.getAttachment());
        view.put("checkpoint", message.getCheckpoint());
        return view;
    }

    private Map<String, Object> runView(Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>(row);
        return view;
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}