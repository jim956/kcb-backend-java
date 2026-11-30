package cn.kcb.timetable.service;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.Rule;
import cn.kcb.timetable.dto.CourseInput;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AdminTimetableService {
    List<Map<String, Object>> terms(String query, Long owner, int offset, int limit);

    List<Map<String, Object>> exportTerms(String query, Long owner);

    Map<String, Object> term(long id);

    long createTerm(long owner, NewTerm data);

    void updateTerm(long id, long version, NewTerm data);

    void deleteTerm(long id);

    Map<String, Object> batchDeleteTerms(List<Long> ids);

    List<Map<String, Object>> courses(long termId);

    long createCourse(long termId, CourseInput body);

    void updateCourse(long termId, long courseId, CourseInput body);

    void deleteCourse(long termId, long courseId);

    List<Rule> rules(long termId);

    List<Change> changes(long termId, long ruleId);

    void saveRule(long termId, long version, Rule rule);

    void deleteRule(long termId, long version, long ruleId);

    void changeRule(long termId, long version, long ruleId, Change change);

    void restoreRule(long termId, long version, long ruleId, LocalDate date);
}