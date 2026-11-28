package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("course_rule")
public class CourseRuleEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long termId;
    private Long courseId;
    private Integer weekday;
    private Integer firstSlot;
    private Integer lastSlot;
    private String weeks;
    private String location;
}