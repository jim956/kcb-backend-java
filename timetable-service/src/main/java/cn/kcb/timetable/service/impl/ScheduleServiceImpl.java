package cn.kcb.timetable.service.impl;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.Lesson;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.ProjectionPiece;
import cn.kcb.common.api.ProjectionSource;
import cn.kcb.common.api.Rule;
import cn.kcb.common.api.Slot;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.TermSnapshot;
import cn.kcb.common.api.Week;
import cn.kcb.timetable.entity.CourseEntity;
import cn.kcb.timetable.entity.CourseRuleEntity;
import cn.kcb.timetable.entity.ExceptionView;
import cn.kcb.timetable.entity.KnowledgeEventOutboxEntity;
import cn.kcb.timetable.entity.SlotEntity;
import cn.kcb.timetable.entity.TermEntity;
import cn.kcb.timetable.mapper.CourseMapper;
import cn.kcb.timetable.mapper.CourseRuleMapper;
import cn.kcb.timetable.mapper.KnowledgeEventOutboxMapper;
import cn.kcb.timetable.mapper.ScheduleExceptionMapper;
import cn.kcb.timetable.mapper.SlotMapper;
import cn.kcb.timetable.mapper.TermMapper;
import cn.kcb.timetable.service.ScheduleService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.sql.Date;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScheduleServiceImpl implements ScheduleService {
    private final TermMapper terms;
    private final SlotMapper slots;
    private final CourseMapper courses;
    private final CourseRuleMapper rules;
    private final ScheduleExceptionMapper exceptions;
    private final KnowledgeEventOutboxMapper events;
    private final Clock clock;

    public ScheduleServiceImpl(TermMapper terms, SlotMapper slots, CourseMapper courses,
                               CourseRuleMapper rules, ScheduleExceptionMapper exceptions,
                               KnowledgeEventOutboxMapper events, Clock clock) {
        this.terms = terms;
        this.slots = slots;
        this.courses = courses;
        this.rules = rules;
        this.exceptions = exceptions;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public List<Term> terms(long owner) {
        return terms.selectList(new LambdaQueryWrapper<TermEntity>()
                        .eq(TermEntity::getOwner, owner)
                        .orderByDesc(TermEntity::getMonday))
                .stream().map(this::term).toList();
    }

    @Override
    public Term term(long owner, long id, boolean lock) {
        TermEntity entity = lock
                ? terms.selectForUpdate(owner, id)
                : terms.selectOne(new LambdaQueryWrapper<TermEntity>()
                        .eq(TermEntity::getOwner, owner).eq(TermEntity::getId, id));
        if (entity == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return term(entity);
    }

    @Override
    @Transactional
    public long create(long owner, NewTerm data) {
        require(named(data.name(), 80) && data.monday() != null
                        && data.monday().getDayOfWeek() == DayOfWeek.MONDAY
                        && data.weeks() >= 1 && data.weeks() <= 53,
                "请填写学期名、起始周一及 1–53 教学周");
        try {
            ZoneId.of(Objects.toString(data.zone(), ""));
        } catch (DateTimeException e) {
            throw bad("校区时区无效");
        }
        require(data.slots() != null && !data.slots().isEmpty() && data.slots().size() <= 30, "请设置节次");
        int number = 1;
        LocalTime end = LocalTime.MIN;
        for (Slot slot : data.slots()) {
            require(slot.number() == number++ && slot.startTime() != null && slot.endTime() != null
                            && !slot.startTime().isBefore(end) && slot.endTime().isAfter(slot.startTime()),
                    "节次需连续编号且按时间顺序排列");
            end = slot.endTime();
        }
        TermEntity entity = new TermEntity();
        entity.setOwner(owner);
        entity.setName(data.name());
        entity.setMonday(data.monday());
        entity.setWeeks(data.weeks());
        entity.setZone(data.zone());
        entity.setVersion(1L);
        terms.insert(entity);
        long id = Objects.requireNonNull(entity.getId());
        for (Slot slot : data.slots()) {
            SlotEntity row = new SlotEntity();
            row.setTermId(id);
            row.setNumber(slot.number());
            row.setStartTime(slot.startTime());
            row.setEndTime(slot.endTime());
            slots.insert(row);
        }
        return id;
    }

    @Override
    public List<Slot> slots(long termId) {
        return slots.selectByTerm(termId).stream()
                .map(s -> new Slot(s.getNumber(), s.getStartTime(), s.getEndTime()))
                .toList();
    }

    @Override
    public List<Rule> rules(long termId) {
        List<CourseRuleEntity> rows = rules.selectList(new LambdaQueryWrapper<CourseRuleEntity>()
                .eq(CourseRuleEntity::getTermId, termId)
                .orderByAsc(CourseRuleEntity::getId));
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, CourseEntity> coursesById = new HashMap<>();
        for (CourseEntity course : courses.selectBatchIds(
                rows.stream().map(CourseRuleEntity::getCourseId).distinct().toList())) {
            coursesById.put(course.getId(), course);
        }
        return rows.stream()
                .filter(row -> coursesById.containsKey(row.getCourseId()))
                .map(row -> rule(row, coursesById.get(row.getCourseId())))
                .toList();
    }

    @Override
    public Term editing(long owner, long id, long expected) {
        Term result = term(owner, id, true);
        if (result.version() != expected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "课表已变更，请刷新");
        }
        return result;
    }

    @Override
    public void checkRule(Term term, Rule rule, int slotCount) {
        require(named(rule.course(), 120) && rule.location() != null && rule.location().length() <= 120,
                "课程名或地点无效");
        require(rule.weekday() >= 1 && rule.weekday() <= 7 && rule.firstSlot() >= 1
                        && rule.lastSlot() >= rule.firstSlot() && rule.lastSlot() <= slotCount,
                "星期或节次越界");
        require(rule.weeks() != null && !rule.weeks().isEmpty()
                        && rule.weeks().stream().allMatch(w -> w != null && w >= 1 && w <= term.weeks()),
                "周次无效");
    }

    @Override
    public void writeRule(Term term, Rule rule, int slotCount) {
        checkRule(term, rule, slotCount);
        String weeks = String.join(",", new TreeSet<>(rule.weeks()).stream()
                .map(String::valueOf).toList());
        String teacher = Objects.toString(rule.teacher(), "");
        require(teacher.length() <= 120, "教师姓名过长");
        Long courseId = rule.courseId();
        if (rule.id() != 0) {
            Rule previous = findRule(term.id(), rule.id());
            require(courseId == null || courseId.equals(previous.courseId()), "规则不属于这门课");
            courseId = previous.courseId();
        }
        if (courseId == null) {
            CourseEntity existing = courses.find(term.id(), rule.course(), teacher);
            if (existing != null) {
                courseId = existing.getId();
            } else {
                CourseEntity course = new CourseEntity();
                course.setTermId(term.id());
                course.setName(rule.course());
                course.setTeacher(teacher);
                courses.insert(course);
                courseId = Objects.requireNonNull(course.getId());
            }
        } else {
            require(courses.countInTerm(courseId, term.id()) > 0, "课程不在当前学期");
            courses.updateName(courseId, term.id(), rule.course(), teacher);
        }
        if (rule.id() == 0) {
            CourseRuleEntity entity = new CourseRuleEntity();
            entity.setTermId(term.id());
            entity.setCourseId(courseId);
            entity.setWeekday(rule.weekday());
            entity.setFirstSlot(rule.firstSlot());
            entity.setLastSlot(rule.lastSlot());
            entity.setWeeks(weeks);
            entity.setLocation(rule.location());
            rules.insert(entity);
        } else {
            rules.update(null, new LambdaUpdateWrapper<CourseRuleEntity>()
                    .eq(CourseRuleEntity::getId, rule.id())
                    .eq(CourseRuleEntity::getTermId, term.id())
                    .set(CourseRuleEntity::getWeekday, rule.weekday())
                    .set(CourseRuleEntity::getFirstSlot, rule.firstSlot())
                    .set(CourseRuleEntity::getLastSlot, rule.lastSlot())
                    .set(CourseRuleEntity::getWeeks, weeks)
                    .set(CourseRuleEntity::getLocation, rule.location()));
        }
    }

    @Override
    @Transactional
    public void save(long owner, long id, long version, Rule rule) {
        Term term = editing(owner, id, version);
        writeRule(term, rule, slots(id).size());
        bump(id);
    }

    @Override
    @Transactional
    public void remove(long owner, long id, long version, long ruleId) {
        editing(owner, id, version);
        Rule previous = findRule(id, ruleId);
        require(rules.deleteRule(id, ruleId) == 1, "排课规则不存在");
        if (rules.countByCourse(previous.courseId()) == 0) {
            courses.deleteById(previous.courseId());
        }
        bump(id);
    }

    private Rule findRule(long term, long id) {
        return rules(term).stream().filter(r -> r.id() == id).findFirst()
                .orElseThrow(() -> bad("规则不存在"));
    }

    @Override
    @Transactional
    public void change(long owner, long id, long version, long ruleId, Change change) {
        Term term = editing(owner, id, version);
        Rule rule = findRule(id, ruleId);
        require(change.originalDate() != null && scheduled(term, rule, change.originalDate()),
                "原日期没有这节课");
        if (change.targetDate() != null) {
            require(inside(term, change.targetDate()) && change.firstSlot() != null
                            && change.lastSlot() != null && change.firstSlot() >= 1
                            && change.lastSlot() >= change.firstSlot()
                            && change.lastSlot() <= slots(id).size(),
                    "补课日期或节次无效");
        }
        exceptions.upsert(ruleId, change.originalDate(), change.targetDate(),
                change.firstSlot(), change.lastSlot());
        bump(id);
    }

    @Override
    public List<Change> changes(long owner, long id, long ruleId) {
        term(owner, id, false);
        findRule(id, ruleId);
        return exceptions.selectByRule(ruleId).stream()
                .map(e -> new Change(e.getOriginalDate(), e.getTargetDate(),
                        e.getFirstSlot(), e.getLastSlot()))
                .toList();
    }

    @Override
    @Transactional
    public void restore(long owner, long id, long version, long ruleId, LocalDate original) {
        editing(owner, id, version);
        findRule(id, ruleId);
        if (exceptions.delete(ruleId, original) != 0) {
            bump(id);
        }
    }

    @Override
    public void bump(long id) {
        terms.bump(id);
        Long version = terms.version(id);
        KnowledgeEventOutboxEntity event = new KnowledgeEventOutboxEntity();
        event.setId(UUID.randomUUID().toString());
        event.setDoc(Long.toString(id));
        event.setVersion(version);
        event.setDeleted(false);
        event.setPublished(false);
        events.insert(event);
    }

    @Override
    public boolean inside(Term term, LocalDate date) {
        return within(term, date);
    }

    @Override
    public TermSnapshot projectionSnapshot(long termId) {
        TermEntity entity = terms.selectById(termId);
        return entity == null ? null
                : new TermSnapshot(entity.getOwner(), entity.getVersion(), "ready");
    }

    @Override
    public List<ProjectionPiece> projectionPieces(long termId, long version) {
        return rules(termId).stream()
                .map(rule -> new ProjectionPiece((int) rule.id(), 1, rule.course(), rule.course(),
                        rule.teacher(), rule.location()))
                .toList();
    }

    @Override
    public List<ProjectionSource> projectionSources() {
        return terms.selectList(null).stream()
                .map(t -> new ProjectionSource(Long.toString(t.getId()), t.getVersion(), false))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Week week(long owner, long id, LocalDate selected) {
        Term term = term(owner, id, false);
        ZonedDateTime now = ZonedDateTime.now(clock.withZone(ZoneId.of(term.zone())));
        LocalDate monday = (selected == null ? now.toLocalDate() : selected).with(DayOfWeek.MONDAY);
        List<Slot> slots = slots(id);
        Map<Long, Map<LocalDate, Change>> changes = new HashMap<>();
        for (ExceptionView view : exceptions.selectByTerm(id)) {
            Change change = new Change(view.getOriginalDate(), view.getTargetDate(),
                    view.getFirstSlot(), view.getLastSlot());
            changes.computeIfAbsent(view.getRuleId(), k -> new HashMap<>())
                    .put(change.originalDate(), change);
        }
        List<Lesson> lessons = new ArrayList<>();
        for (Rule rule : rules(id)) {
            for (int week : rule.weeks()) {
                LocalDate original = term.monday().plusWeeks(week - 1L)
                        .plusDays(rule.weekday() - 1L);
                Change change = changes.getOrDefault(rule.id(), Map.of()).get(original);
                LocalDate date = change == null ? original : change.targetDate();
                if (date == null || date.isBefore(monday) || !date.isBefore(monday.plusWeeks(1))) {
                    continue;
                }
                int first = change == null ? rule.firstSlot() : change.firstSlot();
                int last = change == null ? rule.lastSlot() : change.lastSlot();
                lessons.add(new Lesson(rule.id(), rule.course(), rule.location(), date, original,
                        first, last, slots.get(first - 1).startTime(), slots.get(last - 1).endTime()));
            }
        }
        lessons.sort(Comparator.comparing(Lesson::date)
                .thenComparing(Lesson::startTime).thenComparing(Lesson::ruleId));
        return new Week(term, number(term, monday), monday, slots, lessons,
                now.toLocalDate(), now.toLocalTime().withNano(0));
    }

    private Term term(TermEntity entity) {
        return new Term(entity.getId(), entity.getName(), entity.getMonday(),
                entity.getWeeks(), entity.getZone(), entity.getVersion());
    }

    private Rule rule(CourseRuleEntity entity, CourseEntity course) {
        List<Integer> weeks = Arrays.stream(entity.getWeeks().split(","))
                .map(Integer::valueOf).toList();
        return new Rule(entity.getId(), course.getName(), entity.getWeekday(), entity.getFirstSlot(),
                entity.getLastSlot(), weeks, entity.getLocation(), course.getTeacher(),
                entity.getCourseId());
    }

    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static void require(boolean valid, String reason) {
        if (!valid) {
            throw bad(reason);
        }
    }

    private static boolean named(String value, int max) {
        return value != null && !value.isBlank() && value.length() <= max;
    }

    public static boolean within(Term term, LocalDate date) {
        return !date.isBefore(term.monday()) && date.isBefore(term.monday().plusWeeks(term.weeks()));
    }

    private static int number(Term term, LocalDate date) {
        return 1 + (int) Math.floorDiv(ChronoUnit.DAYS.between(term.monday(), date), 7);
    }

    private static boolean scheduled(Term term, Rule rule, LocalDate date) {
        return within(term, date) && date.getDayOfWeek().getValue() == rule.weekday()
                && rule.weeks().contains(number(term, date));
    }
}