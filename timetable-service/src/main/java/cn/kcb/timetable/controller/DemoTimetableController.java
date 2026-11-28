package cn.kcb.timetable.controller;

import cn.kcb.timetable.dto.DemoWeek;
import cn.kcb.timetable.service.DemoTimetableService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoTimetableController {
    private final DemoTimetableService timetable;

    public DemoTimetableController(DemoTimetableService timetable) {
        this.timetable = timetable;
    }

    @GetMapping("/api/demo/timetable")
    public ResponseEntity<DemoWeek> week() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(timetable.getWeek());
    }
}