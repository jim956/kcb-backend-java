package cn.kcb.timetable;

import java.time.*;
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
public class Sharing {
    record Friend(long otherId,boolean accepted,boolean incoming) {}
    record Group(long id,String name,boolean accepted) {}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    record Period(Instant start,Instant end,String course,String location) {}
    record Shared(long member,String state,List<Period> periods) {}
    record Match(List<Long> members,Long groupId,LocalDate date,LocalTime start,LocalTime end,String zone,int minimumMinutes) {}
    record Gap(Instant start,Instant end) {}
    record Result(int participants,boolean covered,List<Long> missing,List<Gap> free) {}
    private final JdbcClient db;
    private final Schedule schedule;
    public Sharing(JdbcClient db,Schedule schedule){this.db=db;this.schedule=schedule;}
    static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.FORBIDDEN);}
    private static ResponseStatusException bad(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"输入无效");}

    List<Friend> friends(long owner){
        return db.sql("""
                SELECT IF(low_id=?,high_id,low_id) AS other_id,accepted,requester<>? AS incoming
                FROM friendship WHERE low_id=? OR high_id=? ORDER BY accepted DESC,other_id
                """).params(owner,owner,owner,owner).query(Friend.class).list();
    }
    private void notify(long recipient,String kind,String source){
        db.sql("INSERT INTO social_event(id,recipient,kind,source) VALUES(?,?,?,?)")
                .params(UUID.randomUUID().toString(),recipient,kind,source).update();
    }
    @Transactional
    public void friend(long owner,long target,boolean accept){
        if(target==owner || target<1) throw bad();
        long lo=Math.min(owner,target),hi=Math.max(owner,target);
        if(accept){
            if(db.sql("UPDATE friendship SET accepted=TRUE WHERE low_id=? AND high_id=? AND requester<>?")
                    .params(lo,hi,owner).update()==0 && !connected(owner,target)) throw denied();
        }else {
            int added=db.sql("INSERT IGNORE INTO friendship VALUES(?,?,?,FALSE)").params(lo,hi,owner).update();
            if(added>0) notify(target,"friend",Long.toString(owner));
        }
    }
    boolean connected(long a,long b){
        return db.sql("SELECT COUNT(*) FROM friendship WHERE low_id=? AND high_id=? AND accepted=TRUE")
                .params(Math.min(a,b),Math.max(a,b)).query(Integer.class).single()>0;
    }
    boolean member(long group,long user){
        return db.sql("SELECT COUNT(*) FROM group_member WHERE group_id=? AND member=? AND accepted=TRUE")
                .params(group,user).query(Integer.class).single()>0;
    }
    List<Group> groups(long owner){
        return db.sql("SELECT g.id,g.name,m.accepted FROM group_member m JOIN study_group g ON g.id=m.group_id WHERE m.member=? ORDER BY g.id")
                .param(owner).query(Group.class).list();
    }
    List<Long> members(long owner,long group){
        if(!member(group,owner)) throw denied();
        return db.sql("SELECT member FROM group_member WHERE group_id=? AND accepted=TRUE ORDER BY member")
                .param(group).query(Long.class).list();
    }
    @Transactional
    public long group(long owner,String name){
        if(name==null || name.isBlank() || name.length()>80) throw bad();
        var key=new GeneratedKeyHolder();
        db.sql("INSERT INTO study_group(name) VALUES(?)").param(name).update(key,"id");
        long group=Objects.requireNonNull(key.getKey()).longValue();
        db.sql("INSERT INTO group_member VALUES(?,?,TRUE)").params(group,owner).update();
        return group;
    }
    @Transactional
    public void invite(long owner,long group,long target){
        if(!member(group,owner)||!connected(owner,target)) throw denied();
        int added=db.sql("INSERT IGNORE INTO group_member VALUES(?,?,FALSE)").params(group,target).update();
        if(added>0) notify(target,"invite",Long.toString(group));
    }
    void join(long owner,long group){
        if(db.sql("UPDATE group_member SET accepted=TRUE WHERE group_id=? AND member=?").params(group,owner).update()==0
                && !member(group,owner)) throw denied();
    }
    @Transactional
    public void leave(long owner,long group){
        db.sql("DELETE FROM group_member WHERE group_id=? AND member=?").params(group,owner).update();
        db.sql("DELETE FROM timetable_grant WHERE owner=? AND audience='group' AND target=?").params(owner,group).update();
    }
    void grant(long owner,String audience,long target,String level){
        if(!Set.of("private","busy","detail").contains(level)) throw bad();
        if(!(audience.equals("friend")&&connected(owner,target)) && !(audience.equals("group")&&member(target,owner))) throw denied();
        db.sql("""
                INSERT INTO timetable_grant VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE detail=VALUES(detail)
                """).params(owner,audience,target,level).update();
    }
    private String access(long viewer,long owner,Long group){
        if(group!=null && (!member(group,viewer)||!member(group,owner))) return "private";
        if(owner==viewer) return "detail";
        if(group==null && !connected(viewer,owner)) return "private";
        return db.sql("SELECT detail FROM timetable_grant WHERE owner=? AND audience=? AND target=?")
                .params(owner,group==null?"friend":"group",group==null?viewer:group).query(String.class).optional().orElse("private");
    }
    @Transactional
    public void empty(long owner,long termId,LocalDate date){
        var t=schedule.term(owner,termId,true);
        if(!Schedule.inside(t,date)) throw bad();
        var week=schedule.week(owner,termId,date);
        if(!week.lessons().isEmpty()) throw bad();
        db.sql("INSERT INTO empty_week VALUES(?,?) ON DUPLICATE KEY UPDATE monday=VALUES(monday)").params(termId,week.monday()).update();
    }
    @Transactional(readOnly=true)
    public Shared week(long viewer,long owner,Long group,LocalDate date){
        String access=access(viewer,owner,group);
        if(access.equals("private")) return new Shared(owner,"unshared",List.of());
        var selected=schedule.terms(owner).stream().filter(t->Schedule.inside(t,date)).findFirst();
        if(selected.isEmpty()) return new Shared(owner,"noTerm",List.of());
        var t=selected.get();
        var week=schedule.week(owner,t.id(),date);
        var zone=ZoneId.of(t.zone());
        if(week.lessons().isEmpty()){
            boolean confirmed=db.sql("SELECT COUNT(*) FROM empty_week WHERE term_id=? AND monday=?")
                    .params(t.id(),week.monday()).query(Integer.class).single()>0;
            return new Shared(owner,confirmed?"empty":"unconfirmed",List.of());
        }
        List<Period> periods=week.lessons().stream().map(l->new Period(l.date().atTime(l.startTime()).atZone(zone).toInstant(),
                l.date().atTime(l.endTime()).atZone(zone).toInstant(),access.equals("detail")?l.course():null,
                access.equals("detail")?l.location():null)).toList();
        return new Shared(owner,access,periods);
    }

    @Transactional(readOnly=true)
    public List<Shared> overlay(long viewer,List<Long> selected,Long group,LocalDate date){
        if(selected==null || selected.size()>100 || date==null) throw bad();
        if(group!=null && !member(group,viewer))throw denied();
        return selected.stream().distinct().map(id->week(viewer,id,group,date)).toList();
    }

    @Transactional(readOnly=true)
    public Result match(long viewer,Match m){
        if(m.members()==null || m.members().size()>100 || m.date()==null || m.start()==null || m.end()==null ||
                !m.end().isAfter(m.start()) || m.minimumMinutes()<1 || m.minimumMinutes()>1440) throw bad();
        ZoneId zone;
        try{zone=ZoneId.of(m.zone());}catch(Exception e){throw bad();}
        Instant start=m.date().atTime(m.start()).atZone(zone).toInstant(),end=m.date().atTime(m.end()).atZone(zone).toInstant();
        Set<Long> people=new LinkedHashSet<>(m.members());people.add(viewer);
        List<Long> missing=new ArrayList<>();
        List<Gap> busy=new ArrayList<>();
        for(Long owner:people){
            if(owner==null || access(viewer,owner,m.groupId()).equals("private")){missing.add(owner);continue;}
            var terms=schedule.terms(owner);
            // 跨校区时，查询窗口在成员所在地可能跨越午夜或教学周边界。
            Set<LocalDate> dates=new TreeSet<>();
            for(var t:terms){
                var localZone=ZoneId.of(t.zone());
                var a=start.atZone(localZone).toLocalDate();
                var b=end.minusNanos(1).atZone(localZone).toLocalDate();
                if(Schedule.inside(t,a)||Schedule.inside(t,b)) for(var d=a;!d.isAfter(b);d=d.plusDays(1)) dates.add(d);
            }
            if(dates.isEmpty()){missing.add(owner);continue;}
            for(var date:dates){
                var w=week(viewer,owner,m.groupId(),date);
                if(!Set.of("detail","busy","empty").contains(w.state())){
                    if(!missing.contains(owner)) missing.add(owner);
                    continue;
                }
                for(var p:w.periods()){
                    Instant a=p.start().isAfter(start)?p.start():start,b=p.end().isBefore(end)?p.end():end;
                    if(a.isBefore(b)) busy.add(new Gap(a,b));
                }
            }
        }
        return new Result(people.size(),missing.isEmpty(),missing,missing.isEmpty()?gaps(start,end,m.minimumMinutes(),busy):List.of());
    }

    static List<Gap> gaps(Instant start,Instant end,int minimum,List<Gap> busy){
        List<Gap> free=new ArrayList<>();
        busy.sort(Comparator.comparing(Gap::start));
            Instant cursor=start;
            for(var block:busy){
                if(Duration.between(cursor,block.start()).toMinutes()>=minimum) free.add(new Gap(cursor,block.start()));
                if(block.end().isAfter(cursor)) cursor=block.end();
            }
        if(Duration.between(cursor,end).toMinutes()>=minimum) free.add(new Gap(cursor,end));
        return free;
    }
}
