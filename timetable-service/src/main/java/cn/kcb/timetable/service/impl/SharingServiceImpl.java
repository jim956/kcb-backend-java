package cn.kcb.timetable.service.impl;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.Friend;
import cn.kcb.common.api.Gap;
import cn.kcb.common.api.Group;
import cn.kcb.common.api.MatchResult;
import cn.kcb.common.api.Period;
import cn.kcb.common.api.Shared;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.Week;
import cn.kcb.timetable.entity.EmptyWeekEntity;
import cn.kcb.timetable.entity.FriendView;
import cn.kcb.timetable.entity.GroupMemberEntity;
import cn.kcb.timetable.entity.SocialEventEntity;
import cn.kcb.timetable.entity.StudyGroupEntity;
import cn.kcb.timetable.mapper.EmptyWeekMapper;
import cn.kcb.timetable.mapper.FriendshipMapper;
import cn.kcb.timetable.mapper.GroupMemberMapper;
import cn.kcb.timetable.mapper.SocialEventMapper;
import cn.kcb.timetable.mapper.StudyGroupMapper;
import cn.kcb.timetable.mapper.TimetableGrantMapper;
import cn.kcb.timetable.service.ScheduleService;
import cn.kcb.timetable.service.SharingService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SharingServiceImpl implements SharingService {
    private static final Pattern GROUP = Pattern.compile("g[1-9][0-9]{0,17}");
    private static final Pattern FRIEND = Pattern.compile("f[1-9][0-9]{0,17}\\.[1-9][0-9]{0,17}");

    private final FriendshipMapper friendships;
    private final StudyGroupMapper groups;
    private final GroupMemberMapper members;
    private final TimetableGrantMapper grants;
    private final EmptyWeekMapper emptyWeeks;
    private final SocialEventMapper events;
    private final ScheduleService schedule;

    public SharingServiceImpl(FriendshipMapper friendships, StudyGroupMapper groups,
                              GroupMemberMapper members, TimetableGrantMapper grants,
                              EmptyWeekMapper emptyWeeks, SocialEventMapper events,
                              ScheduleService schedule) {
        this.friendships = friendships;
        this.groups = groups;
        this.members = members;
        this.grants = grants;
        this.emptyWeeks = emptyWeeks;
        this.events = events;
        this.schedule = schedule;
    }

    @Override
    public List<Friend> friends(long owner) {
        return friendships.friends(owner).stream()
                .map(f -> new Friend(f.getOtherId(), Boolean.TRUE.equals(f.getAccepted()),
                        Boolean.TRUE.equals(f.getIncoming())))
                .toList();
    }

    private void notify(long recipient, String kind, String source) {
        SocialEventEntity event = new SocialEventEntity();
        event.setId(UUID.randomUUID().toString());
        event.setRecipient(recipient);
        event.setKind(kind);
        event.setSource(source);
        event.setDelivered(false);
        events.insert(event);
    }

    @Override
    @Transactional
    public void friend(long owner, long target, boolean accept) {
        if (target == owner || target < 1) {
            throw bad();
        }
        long lo = Math.min(owner, target);
        long hi = Math.max(owner, target);
        if (accept) {
            if (friendships.accept(lo, hi, owner) == 0 && !connected(owner, target)) {
                throw denied();
            }
        } else {
            int added = friendships.insertIgnore(lo, hi, owner);
            if (added > 0) {
                notify(target, "friend", Long.toString(owner));
            }
        }
    }

    @Override
    public boolean connected(long a, long b) {
        return friendships.connected(Math.min(a, b), Math.max(a, b)) > 0;
    }

    private boolean member(long group, long user) {
        return members.member(group, user) > 0;
    }

    @Override
    public List<Group> groups(long owner) {
        List<GroupMemberEntity> rows = members.selectList(new LambdaQueryWrapper<GroupMemberEntity>()
                .eq(GroupMemberEntity::getMember, owner)
                .orderByAsc(GroupMemberEntity::getGroupId));
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, StudyGroupEntity> groupsById = new HashMap<>();
        for (StudyGroupEntity group : groups.selectBatchIds(
                rows.stream().map(GroupMemberEntity::getGroupId).distinct().toList())) {
            groupsById.put(group.getId(), group);
        }
        return rows.stream()
                .filter(row -> groupsById.containsKey(row.getGroupId()))
                .map(row -> {
                    StudyGroupEntity group = groupsById.get(row.getGroupId());
                    return new Group(group.getId(), group.getName(),
                            Boolean.TRUE.equals(row.getAccepted()));
                })
                .toList();
    }

    @Override
    public List<Long> members(long owner, long group) {
        if (!member(group, owner)) {
            throw denied();
        }
        return members.members(group);
    }

    @Override
    @Transactional
    public long group(long owner, String name) {
        if (name == null || name.isBlank() || name.length() > 80) {
            throw bad();
        }
        StudyGroupEntity row = new StudyGroupEntity();
        row.setName(name);
        groups.insert(row);
        long id = Objects.requireNonNull(row.getId());
        members.insertOwner(id, owner);
        return id;
    }

    @Override
    @Transactional
    public void invite(long owner, long group, long target) {
        if (!member(group, owner) || !connected(owner, target)) {
            throw denied();
        }
        int added = members.insertIgnore(group, target);
        if (added > 0) {
            notify(target, "invite", Long.toString(group));
        }
    }

    @Override
    public void join(long owner, long group) {
        if (members.accept(group, owner) == 0 && !member(group, owner)) {
            throw denied();
        }
    }

    @Override
    @Transactional
    public void leave(long owner, long group) {
        members.delete(group, owner);
        grants.deleteGroup(owner, group);
    }

    @Override
    public void grant(long owner, String audience, long target, String level) {
        if (!Set.of("private", "busy", "detail").contains(level)) {
            throw bad();
        }
        if (!(audience.equals("friend") && connected(owner, target))
                && !(audience.equals("group") && member(target, owner))) {
            throw denied();
        }
        grants.upsert(owner, audience, target, level);
    }

    private String access(long viewer, long owner, Long group) {
        if (group != null && (!member(group, viewer) || !member(group, owner))) {
            return "private";
        }
        if (owner == viewer) {
            return "detail";
        }
        if (group == null && !connected(viewer, owner)) {
            return "private";
        }
        String level = grants.detail(owner, group == null ? "friend" : "group",
                group == null ? viewer : group);
        return level == null ? "private" : level;
    }

    @Override
    @Transactional
    public void empty(long owner, long termId, LocalDate date) {
        Term term = schedule.term(owner, termId, true);
        if (!ScheduleServiceImpl.within(term, date)) {
            throw bad();
        }
        Week week = schedule.week(owner, termId, date);
        if (!week.lessons().isEmpty()) {
            throw bad();
        }
        emptyWeeks.upsert(termId, week.monday());
    }

    @Override
    @Transactional(readOnly = true)
    public Shared week(long viewer, long owner, Long group, LocalDate date) {
        String access = access(viewer, owner, group);
        if (access.equals("private")) {
            return new Shared(owner, "unshared", List.of());
        }
        Term selected = schedule.terms(owner).stream()
                .filter(t -> ScheduleServiceImpl.within(t, date)).findFirst().orElse(null);
        if (selected == null) {
            return new Shared(owner, "noTerm", List.of());
        }
        Week week = schedule.week(owner, selected.id(), date);
        ZoneId zone = ZoneId.of(selected.zone());
        if (week.lessons().isEmpty()) {
            boolean confirmed = emptyWeeks.exists(selected.id(), week.monday()) > 0;
            return new Shared(owner, confirmed ? "empty" : "unconfirmed", List.of());
        }
        List<Period> periods = week.lessons().stream()
                .map(l -> new Period(l.date().atTime(l.startTime()).atZone(zone).toInstant(),
                        l.date().atTime(l.endTime()).atZone(zone).toInstant(),
                        access.equals("detail") ? l.course() : null,
                        access.equals("detail") ? l.location() : null))
                .toList();
        return new Shared(owner, access, periods);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Shared> overlay(long viewer, List<Long> selected, Long group, LocalDate date) {
        if (selected == null || selected.size() > 100 || date == null) {
            throw bad();
        }
        if (group != null && !member(group, viewer)) {
            throw denied();
        }
        return selected.stream().distinct().map(id -> week(viewer, id, group, date)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MatchResult match(long viewer, AvailabilityMatch match) {
        if (match.members() == null || match.members().size() > 100 || match.date() == null
                || match.start() == null || match.end() == null
                || !match.end().isAfter(match.start())
                || match.minimumMinutes() < 1 || match.minimumMinutes() > 1440) {
            throw bad();
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(match.zone());
        } catch (Exception e) {
            throw bad();
        }
        Instant start = match.date().atTime(match.start()).atZone(zone).toInstant();
        Instant end = match.date().atTime(match.end()).atZone(zone).toInstant();
        Set<Long> people = new LinkedHashSet<>(match.members());
        people.add(viewer);
        List<Long> missing = new ArrayList<>();
        List<Gap> busy = new ArrayList<>();
        for (Long owner : people) {
            if (owner == null || access(viewer, owner, match.groupId()).equals("private")) {
                missing.add(owner);
                continue;
            }
            List<Term> terms = schedule.terms(owner);
            Set<LocalDate> dates = new TreeSet<>();
            for (Term term : terms) {
                ZoneId localZone = ZoneId.of(term.zone());
                LocalDate a = start.atZone(localZone).toLocalDate();
                LocalDate b = end.minusNanos(1).atZone(localZone).toLocalDate();
                if (ScheduleServiceImpl.within(term, a) || ScheduleServiceImpl.within(term, b)) {
                    for (LocalDate d = a; !d.isAfter(b); d = d.plusDays(1)) {
                        dates.add(d);
                    }
                }
            }
            if (dates.isEmpty()) {
                missing.add(owner);
                continue;
            }
            for (LocalDate date : dates) {
                Shared week = week(viewer, owner, match.groupId(), date);
                if (!Set.of("detail", "busy", "empty").contains(week.state())) {
                    if (!missing.contains(owner)) {
                        missing.add(owner);
                    }
                    continue;
                }
                for (Period period : week.periods()) {
                    Instant a = period.start().isAfter(start) ? period.start() : start;
                    Instant b = period.end().isBefore(end) ? period.end() : end;
                    if (a.isBefore(b)) {
                        busy.add(new Gap(a, b));
                    }
                }
            }
        }
        return new MatchResult(people.size(), missing.isEmpty(), missing,
                missing.isEmpty() ? gaps(start, end, match.minimumMinutes(), busy) : List.of());
    }

    static List<Gap> gaps(Instant start, Instant end, int minimum, List<Gap> busy) {
        List<Gap> free = new ArrayList<>();
        busy.sort(Comparator.comparing(Gap::start));
        Instant cursor = start;
        for (Gap block : busy) {
            if (Duration.between(cursor, block.start()).toMinutes() >= minimum) {
                free.add(new Gap(cursor, block.start()));
            }
            if (block.end().isAfter(cursor)) {
                cursor = block.end();
            }
        }
        if (Duration.between(cursor, end).toMinutes() >= minimum) {
            free.add(new Gap(cursor, end));
        }
        return free;
    }

    @Override
    public List<String> visible(long owner) {
        List<String> ids = new ArrayList<>();
        for (Friend friend : friends(owner)) {
            if (friend.accepted()) {
                ids.add("f" + Math.min(owner, friend.otherId()) + "."
                        + Math.max(owner, friend.otherId()));
            }
        }
        for (Group group : groups(owner)) {
            if (group.accepted()) {
                ids.add("g" + group.id());
            }
        }
        return ids;
    }

    @Override
    public List<Long> conversationMembers(long viewer, String conversation) {
        if (conversation == null) {
            throw denied();
        }
        if (GROUP.matcher(conversation).matches()) {
            return members(viewer, Long.parseLong(conversation.substring(1)));
        }
        if (FRIEND.matcher(conversation).matches()) {
            String[] ids = conversation.substring(1).split("\\.");
            long a = Long.parseLong(ids[0]);
            long b = Long.parseLong(ids[1]);
            if (a < b && (a == viewer || b == viewer) && connected(a, b)) {
                return List.of(a, b);
            }
        }
        throw denied();
    }

    static ResponseStatusException denied() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private static ResponseStatusException bad() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "输入无效");
    }
}