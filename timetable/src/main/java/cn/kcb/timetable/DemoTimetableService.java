package cn.kcb.timetable;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

@Service
public class DemoTimetableService {
    public record Lesson(String id, String name, String location, int period,
                         String startTime, String endTime) {}
    public record Day(LocalDate date, int weekday, List<Lesson> lessons) {}
    public record Week(int teachingWeek, String campusTimeZone, List<Day> days) {}

    private static final LocalDate MONDAY = LocalDate.of(2026, 9, 7);
    private static final List<Lesson> MONDAY_LESSONS = List.of(
            new Lesson("math-1", "高等数学", "教学楼 A101", 1, "08:00", "08:45"),
            new Lesson("english-3", "大学英语", "教学楼 B203", 3, "10:00", "10:45")
    );

    private final org.springframework.beans.factory.ObjectProvider<org.springframework.jdbc.core.JdbcTemplate> database;

    public DemoTimetableService(org.springframework.beans.factory.ObjectProvider<org.springframework.jdbc.core.JdbcTemplate> database) {
        this.database = database;
    }

    public Week getWeek() {
        var jdbc = database.getIfAvailable();
        List<Lesson> mondayLessons = jdbc == null ? MONDAY_LESSONS : jdbc.query(
                "SELECT * FROM demo_lesson ORDER BY start_time", (row, index) -> new Lesson(
                        row.getString("id"), row.getString("name"), row.getString("location"),
                        row.getInt("period"), row.getString("start_time").substring(0, 5),
                        row.getString("end_time").substring(0, 5)));
        var days = IntStream.range(0, 7)
                .mapToObj(offset -> new Day(MONDAY.plusDays(offset), offset + 1,
                        offset == 0 ? mondayLessons : List.of()))
                .toList();
        return new Week(1, "Asia/Shanghai", days);
    }
}
