package cn.kcb.timetable.controller;

import cn.kcb.common.api.Change;
import cn.kcb.common.api.NewTerm;
import cn.kcb.common.api.Rule;
import cn.kcb.common.web.AdminGuard;
import cn.kcb.common.web.Csv;
import cn.kcb.timetable.dto.AdminNewTerm;
import cn.kcb.timetable.dto.CourseInput;
import cn.kcb.timetable.dto.IdBatch;
import cn.kcb.timetable.service.AdminTimetableService;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/timetable")
@RequiredArgsConstructor
public class AdminTimetableController {
    private final AdminGuard guard;
    private final AdminTimetableService timetable;

    @GetMapping("/terms")
    public List<Map<String, Object>> terms(@RequestHeader("Authorization") String authorization,
                                           @RequestParam(defaultValue = "") String query,
                                           @RequestParam(required = false) Long owner,
                                           @RequestParam(defaultValue = "0") int offset,
                                           @RequestParam(defaultValue = "100") int limit) {
        guard.require(authorization);
        return timetable.terms(query, owner, offset, limit);
    }

    @GetMapping("/terms/export")
    public ResponseEntity<byte[]> export(@RequestHeader("Authorization") String authorization,
                                         @RequestParam(defaultValue = "") String query,
                                         @RequestParam(required = false) Long owner) {
        guard.require(authorization);
        List<List<Object>> rows = timetable.exportTerms(query, owner).stream()
                .map(row -> Arrays.asList(row.get("id"), row.get("owner"), row.get("name"),
                        row.get("monday"), row.get("weeks"), row.get("zone"), row.get("version")))
                .toList();
        return Csv.export("term.csv",
                List.of("id", "owner", "name", "monday", "weeks", "zone", "version"), rows);
    }

    @GetMapping("/terms/{id}")
    public Map<String, Object> term(@RequestHeader("Authorization") String authorization,
                                    @PathVariable long id) {
        guard.require(authorization);
        return timetable.term(id);
    }

    @PostMapping("/terms")
    public Map<String, Long> create(@RequestHeader("Authorization") String authorization,
                                    @RequestBody AdminNewTerm body) {
        guard.require(authorization);
        if (body == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "请填写学期信息");
        }
        NewTerm term = new NewTerm(body.name(), body.monday(), body.weeks(), body.zone(),
                body.slots());
        return Map.of("id", timetable.createTerm(body.owner(), term));
    }

    @PutMapping("/terms/{id}")
    public void update(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id,
                       @RequestParam long version,
                       @RequestBody NewTerm body) {
        guard.require(authorization);
        timetable.updateTerm(id, version, body);
    }

    @DeleteMapping("/terms/{id}")
    public void delete(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id) {
        guard.require(authorization);
        timetable.deleteTerm(id);
    }

    @PostMapping("/terms/batch-delete")
    public Map<String, Object> batchDelete(@RequestHeader("Authorization") String authorization,
                                           @RequestBody IdBatch body) {
        guard.require(authorization);
        return timetable.batchDeleteTerms(body == null ? null : body.ids());
    }

    @GetMapping("/terms/{id}/courses")
    public List<Map<String, Object>> courses(@RequestHeader("Authorization") String authorization,
                                             @PathVariable long id) {
        guard.require(authorization);
        return timetable.courses(id);
    }

    @PostMapping("/terms/{id}/courses")
    public Map<String, Long> createCourse(@RequestHeader("Authorization") String authorization,
                                          @PathVariable long id,
                                          @RequestBody CourseInput body) {
        guard.require(authorization);
        return Map.of("id", timetable.createCourse(id, body));
    }

    @PutMapping("/terms/{id}/courses/{courseId}")
    public void updateCourse(@RequestHeader("Authorization") String authorization,
                             @PathVariable long id,
                             @PathVariable long courseId,
                             @RequestBody CourseInput body) {
        guard.require(authorization);
        timetable.updateCourse(id, courseId, body);
    }

    @DeleteMapping("/terms/{id}/courses/{courseId}")
    public void deleteCourse(@RequestHeader("Authorization") String authorization,
                             @PathVariable long id,
                             @PathVariable long courseId) {
        guard.require(authorization);
        timetable.deleteCourse(id, courseId);
    }

    @GetMapping("/terms/{id}/rules")
    public List<Rule> rules(@RequestHeader("Authorization") String authorization,
                            @PathVariable long id) {
        guard.require(authorization);
        return timetable.rules(id);
    }

    @PostMapping("/terms/{id}/rules")
    public void saveRule(@RequestHeader("Authorization") String authorization,
                         @PathVariable long id,
                         @RequestParam long version,
                         @RequestBody Rule body) {
        guard.require(authorization);
        timetable.saveRule(id, version, body);
    }

    @DeleteMapping("/terms/{id}/rules/{ruleId}")
    public void deleteRule(@RequestHeader("Authorization") String authorization,
                           @PathVariable long id,
                           @PathVariable long ruleId,
                           @RequestParam long version) {
        guard.require(authorization);
        timetable.deleteRule(id, version, ruleId);
    }

    @GetMapping("/terms/{id}/rules/{ruleId}/exceptions")
    public List<Change> changes(@RequestHeader("Authorization") String authorization,
                                @PathVariable long id,
                                @PathVariable long ruleId) {
        guard.require(authorization);
        return timetable.changes(id, ruleId);
    }

    @PutMapping("/terms/{id}/rules/{ruleId}/exception")
    public void change(@RequestHeader("Authorization") String authorization,
                       @PathVariable long id,
                       @PathVariable long ruleId,
                       @RequestParam long version,
                       @RequestBody Change body) {
        guard.require(authorization);
        timetable.changeRule(id, version, ruleId, body);
    }

    @DeleteMapping("/terms/{id}/rules/{ruleId}/exceptions/{date}")
    public void restore(@RequestHeader("Authorization") String authorization,
                        @PathVariable long id,
                        @PathVariable long ruleId,
                        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        @RequestParam long version) {
        guard.require(authorization);
        timetable.restoreRule(id, version, ruleId, date);
    }
}