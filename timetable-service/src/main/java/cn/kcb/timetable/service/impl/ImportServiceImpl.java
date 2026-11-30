package cn.kcb.timetable.service.impl;

import cn.kcb.common.api.Rule;
import cn.kcb.common.api.Term;
import cn.kcb.common.feign.FileClient;
import cn.kcb.timetable.dto.ConfirmImport;
import cn.kcb.timetable.dto.CreateImport;
import cn.kcb.timetable.dto.EditImport;
import cn.kcb.timetable.dto.ImportPreview;
import cn.kcb.timetable.dto.ImportRow;
import cn.kcb.timetable.entity.TaskAuditEntity;
import cn.kcb.timetable.entity.TimetableImportEntity;
import cn.kcb.timetable.mapper.TaskAuditMapper;
import cn.kcb.timetable.mapper.TimetableImportMapper;
import cn.kcb.timetable.service.ImportService;
import cn.kcb.timetable.service.ScheduleService;
import cn.kcb.timetable.util.ImportParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ImportServiceImpl implements ImportService {
    private final TimetableImportMapper imports;
    private final TaskAuditMapper audits;
    private final ScheduleService schedule;
    private final ImportParser parser;
    private final ObjectMapper json;
    private final FileClient files;

    @Override
    public String create(long owner, String authorization, CreateImport command) {
        Term term = schedule.term(owner, command.termId(), false);
        if (!Set.of("xlsx", "grid", "ocr").contains(command.format())) {
            throw bad("未知模板");
        }
        ResponseEntity<byte[]> remote;
        try {
            remote = files.file(authorization, command.fileId());
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "无法读取该文件");
        }
        String mime = String.valueOf(remote.getHeaders().getContentType());
        if (command.format().equals("ocr")
                ? !mime.startsWith("image/") : !mime.contains("spreadsheetml.sheet")) {
            throw bad("格式与文件不符");
        }
        TimetableImportEntity row = new TimetableImportEntity();
        row.setId(UUID.randomUUID().toString());
        row.setOwner(owner);
        row.setTermId(command.termId());
        row.setFileId(command.fileId());
        row.setFormat(command.format());
        row.setPayload(Objects.requireNonNull(remote.getBody()));
        row.setState("queued");
        row.setVersion(1L);
        row.setBaseVersion(term.version());
        row.setInserted(0);
        imports.insert(row);
        return row.getId();
    }

    private TimetableImportEntity get(long owner, String id, boolean lock) {
        TimetableImportEntity entity = lock ? imports.findForUpdate(owner, id) : imports.find(owner, id);
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return entity;
    }

    private List<ImportRow> rows(TimetableImportEntity entity) {
        if (entity.getDraft() == null) {
            return List.of();
        }
        try {
            return json.readValue(entity.getDraft(), new TypeReference<List<ImportRow>>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String encode(List<ImportRow> rows) {
        try {
            return json.writeValueAsString(rows);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private List<ImportRow> validate(Term term, List<ImportRow> rows) {
        int count = schedule.slots(term.id()).size();
        if (rows == null || rows.size() > 4000) {
            throw bad("草稿行数超限");
        }
        List<ImportRow> result = new ArrayList<>();
        for (ImportRow row : rows) {
            if (row == null) {
                throw bad("空草稿行");
            }
            String error = "";
            if (!row.excluded()) {
                try {
                    Rule rule = ImportParser.rule(row, term.weeks());
                    schedule.checkRule(term, rule, count);
                } catch (ResponseStatusException e) {
                    error = e.getReason();
                } catch (RuntimeException e) {
                    error = "请核对星期、开始节、结束节及周次";
                }
            }
            result.add(new ImportRow(row.source(), row.course(), row.weekday(), row.first(),
                    row.last(), row.weeks(), row.location(), row.excluded(), row.evidence(), error));
        }
        return result;
    }

    @Override
    @Transactional
    public void parse(String id) throws Exception {
        TimetableImportEntity queued = imports.queued(id);
        if (queued == null) {
            return;
        }
        List<ImportRow> parsed = parser.parse(queued.getPayload(), queued.getFormat());
        if (parsed.isEmpty()) {
            throw bad("未能提取课程行，请核对文件与模板");
        }
        Term term = schedule.term(queued.getOwner(), queued.getTermId(), false);
        imports.parsed(id, encode(validate(term, parsed)));
    }

    @Override
    @Transactional(readOnly = true)
    public ImportPreview preview(long owner, String id) {
        TimetableImportEntity entity = get(owner, id, false);
        Term term = schedule.term(owner, entity.getTermId(), false);
        List<ImportRow> rows = rows(entity);
        List<Integer> conflicts = new ArrayList<>();
        if (!Objects.equals(entity.getBaseVersion(), term.version())
                && "draft".equals(entity.getState())) {
            List<Rule> rules = schedule.rules(term.id());
            for (ImportRow row : rows) {
                if (!row.excluded() && row.error().isEmpty()) {
                    Rule rule = ImportParser.rule(row, term.weeks());
                    if (rules.stream().anyMatch(old -> old.weekday() == rule.weekday()
                            && old.firstSlot() <= rule.lastSlot()
                            && old.lastSlot() >= rule.firstSlot()
                            && !Collections.disjoint(old.weeks(), rule.weeks()))) {
                        conflicts.add(row.source());
                    }
                }
            }
        }
        return new ImportPreview(id, entity.getTermId(), entity.getFileId(), entity.getFormat(),
                entity.getState(), entity.getVersion(), entity.getBaseVersion(), term.version(),
                entity.getError(), entity.getInserted() == null ? 0 : entity.getInserted(),
                rows, conflicts);
    }

    @Override
    @Transactional
    public void edit(long owner, String id, EditImport edit) {
        TimetableImportEntity entity = get(owner, id, true);
        if (!"draft".equals(entity.getState()) || entity.getVersion() != edit.version()) {
            throw conflict();
        }
        Term term = schedule.term(owner, entity.getTermId(), false);
        imports.redraft(id, encode(validate(term, edit.rows())));
    }

    @Override
    @Transactional
    public ImportPreview confirm(long owner, String id, ConfirmImport command) {
        if (command.key() == null || command.key().isBlank() || command.key().length() > 80) {
            throw bad("确认键无效");
        }
        TimetableImportEntity entity = get(owner, id, true);
        if ("confirmed".equals(entity.getState()) && command.key().equals(entity.getConfirmKey())) {
            return preview(owner, id);
        }
        if (!"draft".equals(entity.getState()) || entity.getVersion() != command.version()) {
            throw conflict();
        }
        Term term = schedule.editing(owner, entity.getTermId(), command.timetableVersion());
        List<ImportRow> rows = validate(term, rows(entity));
        int count = 0;
        int slotCount = schedule.slots(term.id()).size();
        for (ImportRow row : rows) {
            if (row.excluded()) {
                continue;
            }
            if (!row.error().isBlank()) {
                throw bad("请核对原行 " + row.source());
            }
            schedule.writeRule(term, ImportParser.rule(row, term.weeks()), slotCount);
            count++;
        }
        if (count == 0) {
            throw bad("请至少选择一行");
        }
        schedule.bump(term.id());
        imports.confirmed(id, command.key(), count);
        return preview(owner, id);
    }

    @Override
    @Transactional
    public void transition(long owner, String id, boolean cancel) {
        TimetableImportEntity entity = get(owner, id, true);
        if (cancel && !"confirmed".equals(entity.getState())) {
            imports.cancel(id);
        } else if (!cancel && "failed".equals(entity.getState())) {
            imports.requeue(id);
        } else {
            throw conflict();
        }
    }

    @Override
    public List<String> history(long owner) {
        return imports.history(owner);
    }

    @Override
    public void fail(String id, String message) {
        imports.failed(id, message.substring(0, Math.min(message.length(), 500)));
    }

    @Override
    public List<Map<String, Object>> tasks(String state, int offset) {
        return imports.tasks(state, Math.max(0, offset));
    }

    @Override
    @Transactional
    public void retry(long operatorId, String id) {
        if (imports.retry(id) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "任务状态已变化");
        }
        audit(operatorId, id);
    }

    @Override
    @Transactional
    public Map<String, Object> retryBatch(long operatorId, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw bad("请选择任务");
        }
        if (ids.size() > 200) {
            throw bad("单次最多重试 200 个任务");
        }
        List<String> applied = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (String id : ids) {
            if (id == null || id.isBlank()) {
                skipped.add(Map.of("id", "", "reason", "任务 ID 为空"));
                continue;
            }
            if (imports.retry(id) == 1) {
                audit(operatorId, id);
                applied.add(id);
            } else {
                skipped.add(Map.of("id", id, "reason", "任务不存在或不是失败状态"));
            }
        }
        return Map.of("applied", applied, "skipped", skipped);
    }

    @Override
    public List<Map<String, Object>> exportTasks(String state) {
        return imports.exportRows(state);
    }

    private void audit(long operatorId, String id) {
        TaskAuditEntity audit = new TaskAuditEntity();
        audit.setOperatorId(operatorId);
        audit.setTaskId(id);
        audit.setOldState("failed");
        audit.setNewState("queued");
        audits.insert(audit);
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "草稿或课表版本已变化");
    }
}