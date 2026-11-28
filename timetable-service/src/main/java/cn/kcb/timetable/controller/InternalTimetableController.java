package cn.kcb.timetable.controller;

import cn.kcb.common.api.ProjectionPiece;
import cn.kcb.common.api.ProjectionSource;
import cn.kcb.common.api.Term;
import cn.kcb.common.api.TermSnapshot;
import cn.kcb.common.api.Week;
import cn.kcb.timetable.service.ScheduleService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/timetable")
public class InternalTimetableController {
    private final ScheduleService schedule;

    public InternalTimetableController(ScheduleService schedule) {
        this.schedule = schedule;
    }

    @GetMapping("/terms")
    public List<Term> terms(@RequestParam("owner") long owner) {
        return schedule.terms(owner);
    }

    @GetMapping("/week")
    public Week week(@RequestParam("owner") long owner,
                     @RequestParam("termId") long termId,
                     @RequestParam(value = "date", required = false)
                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return schedule.week(owner, termId, date);
    }

    @GetMapping("/projection/snapshot")
    public ResponseEntity<TermSnapshot> projectionSnapshot(@RequestParam("termId") long termId) {
        TermSnapshot snapshot = schedule.projectionSnapshot(termId);
        return snapshot == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(snapshot);
    }

    @GetMapping("/projection/pieces")
    public List<ProjectionPiece> projectionPieces(@RequestParam("termId") long termId,
                                                  @RequestParam("version") long version) {
        return schedule.projectionPieces(termId, version);
    }

    @GetMapping("/projection/sources")
    public List<ProjectionSource> projectionSources() {
        return schedule.projectionSources();
    }
}