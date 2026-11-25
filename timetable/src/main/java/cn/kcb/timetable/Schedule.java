package cn.kcb.timetable;

import java.sql.Date;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("mysql")
public class Schedule {
    public record Slot(int number,LocalTime startTime,LocalTime endTime) {}
    public record Term(long id,String name,LocalDate monday,int weeks,String zone,long version) {}
    public record NewTerm(String name,LocalDate monday,int weeks,String zone,List<Slot> slots) {}
    public record Rule(long id,String course,int weekday,int firstSlot,int lastSlot,List<Integer> weeks,String location,String teacher,Long courseId) {}
    public record Change(LocalDate originalDate,LocalDate targetDate,Integer firstSlot,Integer lastSlot) {}
    public record Lesson(long ruleId,String course,String location,LocalDate date,LocalDate originalDate,
                         int firstSlot,int lastSlot,LocalTime startTime,LocalTime endTime) {}
    public record Week(Term term,int teachingWeek,LocalDate monday,List<Slot> slots,List<Lesson> lessons,
                       LocalDate today,LocalTime now) {}
    private final JdbcClient db;
    private final Clock clock;
    public Schedule(JdbcClient db,Clock clock) { this.db=db; this.clock=clock; }

    public List<Term> terms(long owner) {
        return db.sql("SELECT id,name,monday,weeks,zone,version FROM term WHERE owner=? ORDER BY monday DESC")
                .param(owner).query(Term.class).list();
    }
    Term term(long owner,long id,boolean lock) {
        return db.sql("SELECT id,name,monday,weeks,zone,version FROM term WHERE owner=? AND id=?"+(lock?" FOR UPDATE":""))
                .params(owner,id).query(Term.class).optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private static ResponseStatusException bad(String reason) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason); }
    private static void require(boolean valid,String reason) { if (!valid) throw bad(reason); }
    private static boolean named(String value,int max) { return value!=null && !value.isBlank() && value.length()<=max; }

    @Transactional
    public long create(long owner,NewTerm data) {
        require(named(data.name(),80) && data.monday()!=null && data.monday().getDayOfWeek()==DayOfWeek.MONDAY
                && data.weeks()>=1 && data.weeks()<=53,"请填写学期名、起始周一及 1–53 教学周");
        try { ZoneId.of(Objects.toString(data.zone(),"")); } catch (DateTimeException e) { throw bad("校区时区无效"); }
        require(data.slots()!=null && !data.slots().isEmpty() && data.slots().size()<=30,"请设置节次");
        int number=1;
        LocalTime end=LocalTime.MIN;
        for (var slot:data.slots()) {
            require(slot.number()==number++ && slot.startTime()!=null && slot.endTime()!=null &&
                    !slot.startTime().isBefore(end) && slot.endTime().isAfter(slot.startTime()),"节次需连续编号且按时间顺序排列");
            end=slot.endTime();
        }
        var key=new GeneratedKeyHolder();
        db.sql("INSERT INTO term(owner,name,monday,weeks,zone) VALUES(?,?,?,?,?)")
                .params(owner,data.name(),Date.valueOf(data.monday()),data.weeks(),data.zone()).update(key,"id");
        long id=Objects.requireNonNull(key.getKey()).longValue();
        for (var s:data.slots()) db.sql("INSERT INTO slot VALUES(?,?,?,?)")
                .params(id,s.number(),s.startTime(),s.endTime()).update();
        return id;
    }
    List<Slot> slots(long term) {
        return db.sql("SELECT number,start_time,end_time FROM slot WHERE term_id=? ORDER BY number")
                .param(term).query(Slot.class).list();
    }
    List<Rule> rules(long term) {
        return db.sql("SELECT r.*,c.name AS course,c.teacher FROM course_rule r JOIN course c ON c.id=r.course_id WHERE r.term_id=? ORDER BY r.id").param(term)
                .query((r,i)->new Rule(r.getLong("id"),r.getString("course"),r.getInt("weekday"),
                        r.getInt("first_slot"),r.getInt("last_slot"),Arrays.stream(r.getString("weeks").split(","))
                        .map(Integer::valueOf).toList(),r.getString("location"),r.getString("teacher"),r.getLong("course_id"))).list();
    }
    Term editing(long owner,long id,long expected) {
        var result=term(owner,id,true);
        if (result.version()!=expected) throw new ResponseStatusException(HttpStatus.CONFLICT,"课表已变更，请刷新");
        return result;
    }
    void bump(long id) {
        db.sql("UPDATE term SET version=version+1 WHERE id=?").param(id).update();
        db.sql("INSERT INTO knowledge_event(id,doc,version,deleted,domain) SELECT UUID(),CAST(id AS CHAR),version,FALSE,'term' FROM term WHERE id=?").param(id).update();
    }

    void checkRule(Term t,Rule r,int slotCount) {
        require(named(r.course(),120) && r.location()!=null && r.location().length()<=120,"课程名或地点无效");
        require(r.weekday()>=1 && r.weekday()<=7 && r.firstSlot()>=1 && r.lastSlot()>=r.firstSlot()
                && r.lastSlot()<=slotCount,"星期或节次越界");
        require(r.weeks()!=null && !r.weeks().isEmpty()
                && r.weeks().stream().allMatch(w->w!=null && w>=1 && w<=t.weeks()),"周次无效");
    }
    void writeRule(Term t,Rule r,int slotCount) {
        checkRule(t,r,slotCount);
        String weeks=String.join(",",new TreeSet<>(r.weeks()).stream().map(String::valueOf).toList());
        String teacher=Objects.toString(r.teacher(),"");
        require(teacher.length()<=120,"教师姓名过长");
        Long courseId=r.courseId();
        if(r.id()!=0) {
            var previous=findRule(t.id(),r.id());
            require(courseId==null || courseId.equals(previous.courseId()),"规则不属于这门课");
            courseId=previous.courseId();
        }
        if(courseId==null){
            var existing=db.sql("SELECT id FROM course WHERE term_id=? AND name=? AND teacher=? ORDER BY id LIMIT 1")
                    .params(t.id(),r.course(),teacher).query(Long.class).optional();
            if(existing.isPresent())courseId=existing.get();
            else{
                var key=new GeneratedKeyHolder();
                db.sql("INSERT INTO course(term_id,name,teacher) VALUES(?,?,?)").params(t.id(),r.course(),teacher).update(key,"id");
                courseId=Objects.requireNonNull(key.getKey()).longValue();
            }
        } else {
            boolean exists=db.sql("SELECT COUNT(*) FROM course WHERE id=? AND term_id=?")
                    .params(courseId,t.id()).query(Integer.class).single()>0;
            require(exists,"课程不在当前学期");
            db.sql("UPDATE course SET name=?,teacher=? WHERE id=? AND term_id=?")
                    .params(r.course(),teacher,courseId,t.id()).update();
        }
        if(r.id()==0){
            db.sql("INSERT INTO course_rule(term_id,course_id,weekday,first_slot,last_slot,weeks,location) VALUES(?,?,?,?,?,?,?)")
                    .params(t.id(),courseId,r.weekday(),r.firstSlot(),r.lastSlot(),weeks,r.location()).update();
        } else {
            db.sql("UPDATE course_rule SET weekday=?,first_slot=?,last_slot=?,weeks=?,location=? WHERE id=? AND term_id=?")
                    .params(r.weekday(),r.firstSlot(),r.lastSlot(),weeks,r.location(),r.id(),t.id()).update();
        }
    }
    @Transactional
    public void save(long owner,long id,long version,Rule r) {
        var t=editing(owner,id,version);
        writeRule(t,r,slots(id).size());
        bump(id);
    }
    @Transactional
    public void remove(long owner,long id,long version,long rule) {
        editing(owner,id,version);
        var previous=findRule(id,rule);
        require(db.sql("DELETE FROM course_rule WHERE term_id=? AND id=?").params(id,rule).update()==1,"排课规则不存在");
        db.sql("DELETE FROM course WHERE id=? AND NOT EXISTS(SELECT 1 FROM course_rule WHERE course_id=?)")
                .params(previous.courseId(),previous.courseId()).update();
        bump(id);
    }
    private Rule findRule(long term,long id) {
        return rules(term).stream().filter(r->r.id()==id).findFirst().orElseThrow(()->bad("规则不存在"));
    }
    @Transactional
    public void change(long owner,long id,long version,long ruleId,Change c) {
        var t=editing(owner,id,version);
        var rule=findRule(id,ruleId);
        require(c.originalDate()!=null && scheduled(t,rule,c.originalDate()),"原日期没有这节课");
        if (c.targetDate()!=null) {
            require(inside(t,c.targetDate()) && c.firstSlot()!=null && c.lastSlot()!=null
                    && c.firstSlot()>=1 && c.lastSlot()>=c.firstSlot() && c.lastSlot()<=slots(id).size(),"补课日期或节次无效");
        }
        db.sql("""
            INSERT INTO schedule_exception(rule_id,original_date,target_date,first_slot,last_slot) VALUES(?,?,?,?,?)
            ON DUPLICATE KEY UPDATE target_date=VALUES(target_date),first_slot=VALUES(first_slot),last_slot=VALUES(last_slot)
            """).params(Arrays.asList(ruleId,c.originalDate(),c.targetDate(),c.firstSlot(),c.lastSlot())).update();
        bump(id);
    }
    List<Change> changes(long owner,long id,long rule){
        term(owner,id,false);
        findRule(id,rule);
        return db.sql("SELECT original_date,target_date,first_slot,last_slot FROM schedule_exception WHERE rule_id=? ORDER BY original_date")
                .param(rule).query(Change.class).list();
    }
    @Transactional
    public void restore(long owner,long id,long version,long rule,LocalDate original){
        editing(owner,id,version);
        findRule(id,rule);
        int changed=db.sql("DELETE FROM schedule_exception WHERE rule_id=? AND original_date=?").params(rule,original).update();
        if(changed!=0)bump(id);
    }
    static boolean inside(Term t,LocalDate d) { return !d.isBefore(t.monday()) && d.isBefore(t.monday().plusWeeks(t.weeks())); }
    private static int number(Term t,LocalDate date) { return 1+(int)Math.floorDiv(ChronoUnit.DAYS.between(t.monday(),date),7); }
    private static boolean scheduled(Term t,Rule r,LocalDate d) {
        return inside(t,d) && d.getDayOfWeek().getValue()==r.weekday() && r.weeks().contains(number(t,d));
    }
    @Transactional(readOnly=true)
    public Week week(long owner,long id,LocalDate selected) {
        var t=term(owner,id,false);
        var now=ZonedDateTime.now(clock.withZone(ZoneId.of(t.zone())));
        LocalDate monday=(selected==null?now.toLocalDate():selected).with(DayOfWeek.MONDAY);
        var slots=slots(id);
        var changes=new HashMap<Long,Map<LocalDate,Change>>();
        db.sql("""
                SELECT e.* FROM schedule_exception e JOIN course_rule r ON r.id=e.rule_id WHERE r.term_id=?
                """).param(id).query((r,i)-> {
                    var target=r.getDate("target_date");
                    var change=new Change(r.getDate("original_date").toLocalDate(),target==null?null:target.toLocalDate(),
                            r.getInt("first_slot"),r.getInt("last_slot"));
                    changes.computeIfAbsent(r.getLong("rule_id"),k->new HashMap<>()).put(change.originalDate(),change);
                    return change;
                }).list();
        var lessons=new ArrayList<Lesson>();
        for (var rule:rules(id)) for (var w:rule.weeks()) {
            LocalDate original=t.monday().plusWeeks(w-1).plusDays(rule.weekday()-1);
            var change=changes.getOrDefault(rule.id(),Map.of()).get(original);
            LocalDate date=change==null?original:change.targetDate();
            if (date==null || date.isBefore(monday) || !date.isBefore(monday.plusWeeks(1))) continue;
            int first=change==null?rule.firstSlot():change.firstSlot();
            int last=change==null?rule.lastSlot():change.lastSlot();
            lessons.add(new Lesson(rule.id(),rule.course(),rule.location(),date,original,first,last,
                    slots.get(first-1).startTime(),slots.get(last-1).endTime()));
        }
        lessons.sort(Comparator.comparing(Lesson::date).thenComparing(Lesson::startTime).thenComparing(Lesson::ruleId));
        return new Week(t,number(t,monday),monday,slots,lessons,now.toLocalDate(),now.toLocalTime().withNano(0));
    }
}
