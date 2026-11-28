package cn.kcb.timetable.service.impl;

import cn.kcb.timetable.dto.DemoDay;
import cn.kcb.timetable.dto.DemoLesson;
import cn.kcb.timetable.dto.DemoWeek;
import cn.kcb.timetable.entity.DemoLessonEntity;
import cn.kcb.timetable.mapper.DemoLessonMapper;
import cn.kcb.timetable.service.DemoTimetableService;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

@Service
public class DemoTimetableServiceImpl implements DemoTimetableService {
    private static final LocalDate MONDAY = LocalDate.of(2026, 9, 7);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<DemoLesson> FALLBACK = List.of(
            new DemoLesson("math-1", "高等数学", "教学楼 A101", 1, "08:00", "08:45"),
            new DemoLesson("english-3", "大学英语", "教学楼 B203", 3, "10:00", "10:45")
    );

    private final DemoLessonMapper lessons;

    public DemoTimetableServiceImpl(DemoLessonMapper lessons) {
        this.lessons = lessons;
    }

    @Override
    public DemoWeek getWeek() {
        List<DemoLesson> mondayLessons = lessons.ordered().stream()
                .map(this::lesson).toList();
        if (mondayLessons.isEmpty()) {
            mondayLessons = FALLBACK;
        }
        List<DemoLesson> selected = mondayLessons;
        var days = IntStream.range(0, 7)
                .mapToObj(offset -> new DemoDay(MONDAY.plusDays(offset), offset + 1,
                        offset == 0 ? selected : List.of()))
                .toList();
        return new DemoWeek(1, "Asia/Shanghai", days);
    }

    private DemoLesson lesson(DemoLessonEntity entity) {
        return new DemoLesson(entity.getId(), entity.getName(), entity.getLocation(),
                entity.getPeriod(), entity.getStartTime().format(TIME), entity.getEndTime().format(TIME));
    }
}