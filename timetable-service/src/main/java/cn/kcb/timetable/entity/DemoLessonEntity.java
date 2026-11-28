package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalTime;
import lombok.Data;

@Data
@TableName("demo_lesson")
public class DemoLessonEntity {
    @TableId(type = IdType.INPUT)
    private String id;
    private String name;
    private String location;
    private Integer period;
    private LocalTime startTime;
    private LocalTime endTime;
}