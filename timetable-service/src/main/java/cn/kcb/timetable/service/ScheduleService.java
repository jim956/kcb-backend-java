package cn.kcb.timetable.service;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.ProjectionPiece;
import cn.kcb.common.api.ProjectionSource;
import cn.kcb.common.api.Rule;
import cn.kcb.common.api.Slot;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.TermSnapshot;
import cn.kcb.common.api.Week;
import java.time.LocalDate;
import java.util.List;

public interface ScheduleService {
    List<Term> terms(long owner);

    Term term(long owner, long id, boolean lock);

    long create(long owner, NewTerm data);

    List<Slot> slots(long termId);

    List<Rule> rules(long termId);

    Term editing(long owner, long id, long expected);

    void checkRule(Term term, Rule rule, int slotCount);

    void writeRule(Term term, Rule rule, int slotCount);

    void save(long owner, long id, long version, Rule rule);

    void remove(long owner, long id, long version, long rule);

    void change(long owner, long id, long version, long rule, Change change);

    List<Change> changes(long owner, long id, long rule);

    void restore(long owner, long id, long version, long rule, LocalDate date);

    Week week(long owner, long id, LocalDate selected);

    boolean inside(Term term, LocalDate date);

    void bump(long id);

    TermSnapshot projectionSnapshot(long termId);

    List<ProjectionPiece> projectionPieces(long termId, long version);

    List<ProjectionSource> projectionSources();
}