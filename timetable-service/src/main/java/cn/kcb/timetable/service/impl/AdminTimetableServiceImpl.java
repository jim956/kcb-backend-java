package cn.kcb.timetable.service.impl;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.Rule;
import cn.kcb.common.api.Slot;
import cn.kcb.timetable.dto.CourseInput;
import cn.kcb.timetable.entity.CourseEntity;
import cn.kcb.timetable.entity.CourseRuleEntity;
import cn.kcb.timetable.entity.KnowledgeEventOutboxEntity;
import cn.kcb.timetable.entity.SlotEntity;
import cn.kcb.timetable.entity.TermEntity;
import cn.kcb.timetable.mapper.CourseMapper;
import cn.kcb.timetable.mapper.CourseRuleMapper;
import cn.kcb.timetable.mapper.KnowledgeEventOutboxMapper;
import cn.kcb.timetable.mapper.SlotMapper;
import cn.kcb.timetable.mapper.TermMapper;
import cn.kcb.timetable.mapper.TimetableImportMapper;
import cn.kcb.timetable.service.AdminTimetableService;
import cn.kcb.timetable.service.ScheduleService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminTimetableServiceImpl implements AdminTimetableService {
    private static final int MAX_PAGE = 500;
    private final TermMapper terms;
    private final SlotMapper slots;
    private final CourseMapper courses;
    private final CourseRuleMapper rules;
    private final TimetableImportMapper imports;
    private final KnowledgeEventOutboxMapper events;
    private final ScheduleService schedule;

    @Override
    public List<Map<String, Object>> terms(String query, Long owner, int offset, int limit) {
        return terms.selectMaps(termQuery(query, owner)
                .select("id", "owner", "name", "monday", "weeks", "zone", "version")
                .orderByAsc("id")
                .last("LIMIT " + page(limit) + " OFFSET " + Math.max(0, offset)));
    }

    @Override
    public List<Map<String, Object>> exportTerms(String query, Long owner) {
        return terms.selectMaps(termQuery(query, owner)
                .select("id", "owner", "name", "monday", "weeks", "zone", "version")
                .orderByAsc("id")
                .last("LIMIT 10000"));
    }

    private QueryWrapper<TermEntity> termQuery(String query, Long owner) {
        String keyword = query == null ? "" : query.strip();
        return new QueryWrapper<TermEntity>()
                .like(!keyword.isEmpty(), "name", keyword)
                .eq(owner != null, "owner", owner);
    }

    @Override
    public Map<String, Object> term(long id) {
        TermEntity entity = required(id);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", entity.getId());
        view.put("owner", entity.getOwner());
        view.put("name", entity.getName());
        view.put("monday", entity.getMonday());
        view.put("weeks", entity.getWeeks());
        view.put("zone", entity.getZone());
        view.put("version", entity.getVersion());
        view.put("slots", schedule.slots(id));
        view.put("courses", courses(id));
        view.put("rules", schedule.rules(id));
        view.put("imports", imports.countByTerm(id));
        return view;
    }

    @Override
    @Transactional
    public long createTerm(long owner, NewTerm data) {
        if (owner <= 0) {
            throw bad("请指定学期所属用户");
        }
        return schedule.create(owner, data);
    }

    @Override
    @Transactional
    public void updateTerm(long id, long version, NewTerm data) {
        TermEntity entity = terms.selectForUpdateById(id);
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "学期不存在");
        }
        if (entity.getVersion() != version) {
            throw conflict("课表已变更，请刷新");
        }
        validate(data);
        List<CourseRuleEntity> existing = ruleRows(id);
        int maxSlot = existing.stream().mapToInt(CourseRuleEntity::getLastSlot).max().orElse(0);
        int maxWeek = existing.stream().flatMap(r -> java.util.Arrays.stream(r.getWeeks().split(",")))
                .mapToInt(Integer::parseInt).max().orElse(0);
        if (data.slots().size() < maxSlot) {
            throw bad("已有排课使用第 " + maxSlot + " 节，不能减少节次");
        }
        if (data.weeks() < maxWeek) {
            throw bad("已有排课使用第 " + maxWeek + " 周，不能减少教学周");
        }
        terms.update(null, new LambdaUpdateWrapper<TermEntity>()
                .eq(TermEntity::getId, id)
                .set(TermEntity::getName, data.name())
                .set(TermEntity::getMonday, data.monday())
                .set(TermEntity::getWeeks, data.weeks())
                .set(TermEntity::getZone, data.zone()));
        slots.deleteByTerm(id);
        writeSlots(id, data.slots());
        schedule.bump(id);
    }

    @Override
    @Transactional
    public void deleteTerm(long id) {
        TermEntity entity = required(id);
        if (imports.countByTerm(id) > 0) {
            throw conflict("该学期仍有导入任务，请先处理相关任务");
        }
        KnowledgeEventOutboxEntity event = new KnowledgeEventOutboxEntity();
        event.setId(UUID.randomUUID().toString());
        event.setDoc(Long.toString(id));
        event.setVersion(entity.getVersion());
        event.setDeleted(true);
        event.setPublished(false);
        events.insert(event);
        terms.deleteById(id);
    }

    @Override
    @Transactional
    public Map<String, Object> batchDeleteTerms(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw bad("请选择学期");
        }
        if (ids.size() > 200) {
            throw bad("单次最多删除 200 个学期");
        }
        List<Long> deleted = new ArrayList<>();
        List<Map<String, String>> skipped = new ArrayList<>();
        for (Long id : ids) {
            if (id == null) {
                skipped.add(Map.of("id", "", "reason", "学期 ID 为空"));
                continue;
            }
            try {
                deleteTerm(id);
                deleted.add(id);
            } catch (ResponseStatusException e) {
                skipped.add(Map.of("id", Long.toString(id),
                        "reason", Objects.toString(e.getReason(), "删除失败")));
            }
        }
        return Map.of("deleted", deleted, "skipped", skipped);
    }

    @Override
    public List<Map<String, Object>> courses(long termId) {
        required(termId);
        return courses.listByTerm(termId).stream().map(this::courseView).toList();
    }

    @Override
    @Transactional
    public long createCourse(long termId, CourseInput body) {
        required(termId);
        String name = courseName(body == null ? null : body.name());
        String teacher = teacher(body == null ? null : body.teacher());
        CourseEntity course = new CourseEntity();
        course.setTermId(termId);
        course.setName(name);
        course.setTeacher(teacher);
        courses.insert(course);
        schedule.bump(termId);
        return Objects.requireNonNull(course.getId());
    }

    @Override
    @Transactional
    public void updateCourse(long termId, long courseId, CourseInput body) {
        required(termId);
        if (courses.findInTerm(termId, courseId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "课程不存在");
        }
        courses.updateName(courseId, termId,
                courseName(body == null ? null : body.name()),
                teacher(body == null ? null : body.teacher()));
        schedule.bump(termId);
    }

    @Override
    @Transactional
    public void deleteCourse(long termId, long courseId) {
        required(termId);
        if (courses.findInTerm(termId, courseId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "课程不存在");
        }
        if (rules.countByCourse(courseId) > 0) {
            throw conflict("课程仍有排课规则，请先删除规则");
        }
        courses.deleteInTerm(termId, courseId);
        schedule.bump(termId);
    }

    @Override
    public List<Rule> rules(long termId) {
        required(termId);
        return schedule.rules(termId);
    }

    @Override
    public List<Change> changes(long termId, long ruleId) {
        TermEntity entity = required(termId);
        return schedule.changes(entity.getOwner(), termId, ruleId);
    }

    @Override
    public void saveRule(long termId, long version, Rule rule) {
        schedule.save(owner(termId), termId, version, rule);
    }

    @Override
    public void deleteRule(long termId, long version, long ruleId) {
        schedule.remove(owner(termId), termId, version, ruleId);
    }

    @Override
    public void changeRule(long termId, long version, long ruleId, Change change) {
        schedule.change(owner(termId), termId, version, ruleId, change);
    }

    @Override
    public void restoreRule(long termId, long version, long ruleId, LocalDate date) {
        schedule.restore(owner(termId), termId, version, ruleId, date);
    }

    private long owner(long termId) {
        return required(termId).getOwner();
    }

    private TermEntity required(long id) {
        TermEntity entity = terms.selectById(id);
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "学期不存在");
        }
        return entity;
    }

    private void validate(NewTerm data) {
        if (data == null) {
            throw bad("请填写学期信息");
        }
        if (data.name() == null || data.name().isBlank() || data.name().length() > 80
                || data.monday() == null || data.monday().getDayOfWeek() != DayOfWeek.MONDAY
                || data.weeks() < 1 || data.weeks() > 53) {
            throw bad("请填写学期名、起始周一及 1–53 教学周");
        }
        try {
            ZoneId.of(Objects.toString(data.zone(), ""));
        } catch (DateTimeException e) {
            throw bad("校区时区无效");
        }
        if (data.slots() == null || data.slots().isEmpty() || data.slots().size() > 30) {
            throw bad("请设置 1–30 个节次");
        }
        int number = 1;
        LocalTime end = LocalTime.MIN;
        for (Slot slot : data.slots()) {
            if (slot.number() != number++ || slot.startTime() == null || slot.endTime() == null
                    || slot.startTime().isBefore(end)
                    || !slot.endTime().isAfter(slot.startTime())) {
                throw bad("节次需连续编号且按时间顺序排列");
            }
            end = slot.endTime();
        }
    }

    private void writeSlots(long termId, List<Slot> rows) {
        for (Slot slot : rows) {
            SlotEntity row = new SlotEntity();
            row.setTermId(termId);
            row.setNumber(slot.number());
            row.setStartTime(slot.startTime());
            row.setEndTime(slot.endTime());
            slots.insert(row);
        }
    }

    private List<CourseRuleEntity> ruleRows(long termId) {
        return rules.selectList(new LambdaQueryWrapper<CourseRuleEntity>()
                .eq(CourseRuleEntity::getTermId, termId));
    }

    private Map<String, Object> courseView(CourseEntity course) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", course.getId());
        view.put("name", course.getName());
        view.put("teacher", course.getTeacher());
        return view;
    }

    private static String courseName(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isEmpty() || name.length() > 120) {
            throw bad("课程名需为 1–120 个字符");
        }
        return name;
    }

    private static String teacher(String value) {
        String teacher = value == null ? "" : value.strip();
        if (teacher.length() > 120) {
            throw bad("教师姓名过长");
        }
        return teacher;
    }

    private static int page(int limit) {
        return Math.min(MAX_PAGE, Math.max(1, limit <= 0 ? 100 : limit));
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}