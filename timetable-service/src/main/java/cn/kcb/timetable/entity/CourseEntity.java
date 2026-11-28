package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("course")
public class CourseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long termId;
    private String name;
    private String teacher;
}