package cn.kcb.timetable.service;

import cn.kcb.common.api.AvailabilityMatch;
import cn.kcb.common.api.Friend;
import cn.kcb.common.api.Group;
import cn.kcb.common.api.MatchResult;
import cn.kcb.common.api.Shared;
import java.time.LocalDate;
import java.util.List;

public interface SharingService {
    List<Friend> friends(long owner);

    void friend(long owner, long target, boolean accept);

    List<Group> groups(long owner);

    long group(long owner, String name);

    List<Long> members(long owner, long group);

    void invite(long owner, long group, long target);

    void join(long owner, long group);

    void leave(long owner, long group);

    void grant(long owner, String audience, long target, String level);

    void empty(long owner, long termId, LocalDate date);

    Shared week(long viewer, long owner, Long group, LocalDate date);

    List<Shared> overlay(long viewer, List<Long> selected, Long group, LocalDate date);

    MatchResult match(long viewer, AvailabilityMatch match);

    List<String> visible(long owner);

    List<Long> conversationMembers(long viewer, String conversation);

    boolean connected(long a, long b);
}